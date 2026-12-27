package com.m1ca.browser.privacy

import android.app.assist.AssistStructure
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews

/**
 * System autofill provider backed by CredentialStore.
 *
 * This is the official path: the keyboard and every app that exposes autofill
 * fields ask Android, and Android asks this service. The in-page JS fill in
 * LoginFormJs still works for WebView fields that autofill does not mark; the
 * two share one credential store.
 *
 * The service declines anything it cannot identify by web domain, and does not
 * offer datasets when the store has no match for that host.
 */
class M1caAutofillService : AutofillService() {

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback
    ) {
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess(null)
            return
        }

        var webDomain: String? = null
        val userFields = ArrayList<AutofillId>()
        val passFields = ArrayList<AutofillId>()

        for (i in 0 until structure.windowNodeCount) {
            collect(structure.getWindowNodeAt(i).rootViewNode, userFields, passFields) { domain ->
                if (webDomain == null) webDomain = domain
            }
        }

        val host = SitePermissions.hostOf(webDomain)
        if (host.isEmpty() || passFields.isEmpty()) {
            callback.onSuccess(null)
            return
        }
        val creds = CredentialStore.listFor(this, host)
        if (creds.isEmpty()) {
            callback.onSuccess(null)
            return
        }

        val response = FillResponse.Builder()
        for (cred in creds.take(3)) {
            val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1)
                .apply { setTextViewText(android.R.id.text1, "${cred.username.ifBlank { cred.host }} · m1ca") }

            val dataset = Dataset.Builder(presentation)
            val passwordId = passFields.first()
            dataset.setValue(passwordId, AutofillValue.forText(cred.password))
            userFields.firstOrNull()?.let { dataset.setValue(it, AutofillValue.forText(cred.username)) }
            response.addDataset(dataset.build())
        }
        callback.onSuccess(response.build())
    }

    override fun onSaveRequest(
        request: SaveRequest,
        cancellationSignal: CancellationSignal,
        callback: SaveCallback
    ) {
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess()
            return
        }
        var webDomain: String? = null
        var username = ""
        var password = ""
        for (i in 0 until structure.windowNodeCount) {
            collectValues(structure.getWindowNodeAt(i).rootViewNode) { domain, user, pass ->
                if (webDomain == null && domain != null) webDomain = domain
                if (user.isNotBlank()) username = user
                if (pass.isNotBlank()) password = pass
            }
        }
        val host = SitePermissions.hostOf(webDomain)
        if (host.isNotEmpty() && password.isNotEmpty()) {
            CredentialStore.save(this, host, username, password)
        }
        callback.onSuccess()
    }

    private fun collect(
        node: AssistStructure.ViewNode?,
        userFields: MutableList<AutofillId>,
        passFields: MutableList<AutofillId>,
        seenDomain: (String?) -> Unit
    ) {
        if (node == null) return
        node.webDomain?.let { seenDomain(it) }
        val id = node.autofillId
        if (id != null) {
            val hint = (node.hint ?: "").lowercase()
            val inputType = node.inputType
            val isPassword = hint.contains("password") || hint.contains("kata sandi") ||
                (inputType and android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) ==
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                (inputType and android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) ==
                android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            if (isPassword && node.autofillType == android.view.View.AUTOFILL_TYPE_TEXT) {
                passFields.add(id)
            } else if (node.autofillType == android.view.View.AUTOFILL_TYPE_TEXT &&
                (hint.contains("user") || hint.contains("email") || hint.contains("mail") ||
                    inputType == android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    inputType == android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
            ) {
                userFields.add(id)
            }
        }
        for (i in 0 until node.childCount) {
            collect(node.getChildAt(i), userFields, passFields, seenDomain)
        }
    }

    private fun collectValues(
        node: AssistStructure.ViewNode?,
        sink: (String?, String, String) -> Unit
    ) {
        if (node == null) return
        val hint = (node.hint ?: "").lowercase()
        val inputType = node.inputType
        val isPassword = hint.contains("password") || hint.contains("kata sandi") ||
            (inputType and android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) ==
            android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            (inputType and android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) ==
            android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        val isUser = hint.contains("user") || hint.contains("email") || hint.contains("mail") ||
            inputType == android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        val text = node.text?.toString().orEmpty()
        if (isPassword || isUser) {
            sink(
                node.webDomain,
                if (isUser) text else "",
                if (isPassword) text else ""
            )
        }
        for (i in 0 until node.childCount) collectValues(node.getChildAt(i), sink)
    }
}
