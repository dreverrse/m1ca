package com.veil.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.veil.browser.bookmarks.BookmarkStore
import com.veil.browser.browser.BrowserTab
import com.veil.browser.browser.TabManager
import com.veil.browser.databinding.ActivityMainBinding
import com.veil.browser.privacy.AdBlockEngine
import com.veil.browser.privacy.PrivacyConfig
import com.veil.browser.privacy.SessionCleanupService
import com.veil.browser.privacy.UrlResolver
import com.veil.browser.ui.BookmarksDialog
import com.veil.browser.ui.PrivacyShieldDialog
import com.veil.browser.ui.TabSwitcherDialog

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var config: PrivacyConfig
    private lateinit var adBlockEngine: AdBlockEngine
    private lateinit var bookmarkStore: BookmarkStore
    private lateinit var tabManager: TabManager

    private var isFindBarOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as VeilApplication
        config = app.privacyConfig
        adBlockEngine = app.adBlockEngine
        bookmarkStore = BookmarkStore(this)

        applyAntiScreenshotFlag(config.antiScreenshot)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Start lightweight task-removal hook so swiping app away from Recents shreds all traces
        runCatching { startService(Intent(this, SessionCleanupService::class.java)) }

        setupTabManager()
        setupAddressBar()
        setupFindBar()
        setupNavigationControls()
        setupBackNavigation()

        val launchUrl = extractIntentUrl(intent)
        tabManager.createTab(initialUrl = launchUrl, switchTo = true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = extractIntentUrl(intent)
        if (!url.isNullOrBlank()) {
            tabManager.createTab(initialUrl = url, switchTo = true)
        }
    }

    override fun onStop() {
        super.onStop()
        if (config.autoWipeOnBackground && !isChangingConfigurations) {
            tabManager.shredAllTabsAndReset()
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            // Ephemeral mode: unconditionally shred all cookies, cache, storage & history on exit
            tabManager.destroyAllOnExit()
        }
        super.onDestroy()
    }

    private fun setupTabManager() {
        tabManager = TabManager(
            context = this,
            container = binding.webContainer,
            adBlockEngine = adBlockEngine,
            config = config,
            bookmarkStore = bookmarkStore,
            listener = object : TabManager.Listener {
                override fun onActiveTabChanged(tab: BrowserTab) {
                    syncUiWithTab(tab)
                }

                override fun onTabsCountChanged(count: Int) {
                    binding.tvTabCount.text = count.toString()
                }

                override fun onProgressChanged(tab: BrowserTab, progress: Int) {
                    if (progress in 1..99 && !tab.isHomePage) {
                        binding.progressBar.visibility = View.VISIBLE
                        binding.progressBar.progress = progress
                    } else {
                        binding.progressBar.visibility = View.GONE
                    }
                }

                override fun onBlockedCountUpdated(tab: BrowserTab, sessionTotal: Int) {
                    if (tabManager.activeTab?.id == tab.id) {
                        updateBlockedBadge(tab.blockedCount)
                    }
                }

                override fun onShowMessage(message: String) {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun setupAddressBar() {
        // Prevent keyboard apps from logging/learning typed URLs or private searches
        binding.etUrl.imeOptions = binding.etUrl.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING

        binding.etUrl.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val input = v.text?.toString().orEmpty()
                hideKeyboard(v)
                v.clearFocus()
                tabManager.loadInputInActiveTab(input)
                true
            } else {
                false
            }
        }

        binding.btnReload.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            if (tab.isHomePage) {
                tabManager.loadHome(tab)
            } else {
                tab.webView.reload()
            }
        }

        binding.btnShield.setOnClickListener {
            PrivacyShieldDialog.show(
                context = this,
                config = config,
                activeTab = tabManager.activeTab,
                sessionBlockedTotal = tabManager.totalBlockedThisSession(),
                sessionStrippedTotal = tabManager.totalStrippedParamsThisSession(),
                blocklistDomainCount = adBlockEngine.domainCount(),
                onConfigChanged = { shouldReload ->
                    tabManager.applyPrivacyConfigToAllTabs(reloadActive = shouldReload)
                },
                onAntiScreenshotChanged = { enabled ->
                    applyAntiScreenshotFlag(enabled)
                }
            )
        }

        binding.btnBurn.setOnClickListener {
            closeFindBar()
            tabManager.shredAllTabsAndReset()
        }

        binding.btnMenu.setOnClickListener { anchor ->
            showOverflowMenu(anchor)
        }
    }

    private fun setupFindBar() {
        binding.etFindQuery.imeOptions =
            binding.etFindQuery.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING

        binding.etFindQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString().orEmpty()
                performFindInPage(query)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        binding.btnFindPrev.setOnClickListener {
            tabManager.activeTab?.webView?.findNext(false)
        }
        binding.btnFindNext.setOnClickListener {
            tabManager.activeTab?.webView?.findNext(true)
        }
        binding.btnFindClose.setOnClickListener {
            closeFindBar()
        }
    }

    private fun setupNavigationControls() {
        binding.btnBack.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            if (tab.webView.canGoBack()) {
                tab.webView.goBack()
            } else if (!tab.isHomePage) {
                tabManager.loadHome(tab)
            }
        }

        binding.btnForward.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            if (tab.webView.canGoForward()) {
                tab.webView.goForward()
            }
        }

        binding.btnHome.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            closeFindBar()
            tabManager.loadHome(tab)
        }

        // Single tap: toggle bookmark on webpage, or open bookmarks list on home page.
        // Long press: always open local bookmarks list.
        binding.btnBookmark.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            if (tab.isHomePage) {
                openBookmarksDialog()
            } else {
                if (bookmarkStore.isBookmarked(tab.currentUrl)) {
                    bookmarkStore.remove(tab.currentUrl)
                    Toast.makeText(this, "Bookmark dihapus", Toast.LENGTH_SHORT).show()
                } else {
                    bookmarkStore.add(tab.title, tab.currentUrl)
                    Toast.makeText(this, "Disimpan ke Bookmark Lokal", Toast.LENGTH_SHORT).show()
                }
                syncUiWithTab(tab)
            }
        }

        binding.btnBookmark.setOnLongClickListener {
            openBookmarksDialog()
            true
        }

        binding.btnTabs.setOnClickListener {
            TabSwitcherDialog.show(
                context = this,
                tabs = tabManager.allTabs,
                activeTabId = tabManager.activeTab?.id,
                onSelectTab = { idx ->
                    closeFindBar()
                    tabManager.switchToTab(idx)
                },
                onCloseTab = { idx ->
                    closeFindBar()
                    tabManager.closeTab(idx)
                },
                onNewTab = {
                    closeFindBar()
                    tabManager.createTab(switchTo = true)
                },
                onBurnAll = {
                    closeFindBar()
                    tabManager.shredAllTabsAndReset()
                }
            )
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isFindBarOpen) {
                    closeFindBar()
                    return
                }
                val tab = tabManager.activeTab
                if (tab != null && tab.webView.canGoBack()) {
                    tab.webView.goBack()
                    return
                }
                if (tab != null && !tab.isHomePage) {
                    tabManager.loadHome(tab)
                    return
                }
                if (tabManager.tabCount > 1) {
                    val idx = tabManager.allTabs.indexOfFirst { it.id == tab?.id }
                    if (idx >= 0) {
                        tabManager.closeTab(idx)
                        return
                    }
                }
                finish()
            }
        })
    }

    private fun showOverflowMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_NEW_TAB, 0, "+ Tab Baru")
        popup.menu.add(0, MENU_FIND, 1, "Cari di Halaman (Find in Page)")
        popup.menu.add(0, MENU_BOOKMARKS, 2, "Daftar Bookmark Lokal")
        popup.menu.add(0, MENU_COPY_URL, 3, "Salin URL Bersih")
        popup.menu.add(
            0,
            MENU_DESKTOP,
            4,
            if (config.desktopMode) "✓ Mode Desktop" else "Mode Desktop"
        )
        popup.menu.add(
            0,
            MENU_JS,
            5,
            if (config.javaScriptEnabled) "Matikan JavaScript (Ultra Ringan)" else "Aktifkan JavaScript"
        )
        popup.menu.add(0, MENU_PRIVACY, 6, "Pengaturan Perisai Privasi")
        popup.menu.add(0, MENU_EXIT_WIPE, 7, "Keluar & Hapus Semua Data")

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_NEW_TAB -> {
                    closeFindBar()
                    tabManager.createTab(switchTo = true)
                    true
                }
                MENU_FIND -> {
                    openFindBar()
                    true
                }
                MENU_BOOKMARKS -> {
                    openBookmarksDialog()
                    true
                }
                MENU_COPY_URL -> {
                    val url = tabManager.activeTab?.currentUrl.orEmpty()
                    if (url.isNotEmpty() && url != UrlResolver.HOME_URL) {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                        Toast.makeText(this, "URL disalin", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
                MENU_DESKTOP -> {
                    config.desktopMode = !config.desktopMode
                    tabManager.applyPrivacyConfigToAllTabs(reloadActive = true)
                    Toast.makeText(
                        this,
                        if (config.desktopMode) "Mode Desktop aktif" else "Mode Mobile aktif",
                        Toast.LENGTH_SHORT
                    ).show()
                    true
                }
                MENU_JS -> {
                    config.javaScriptEnabled = !config.javaScriptEnabled
                    tabManager.applyPrivacyConfigToAllTabs(reloadActive = true)
                    Toast.makeText(
                        this,
                        if (config.javaScriptEnabled) "JavaScript diaktifkan" else "JavaScript dimatikan",
                        Toast.LENGTH_SHORT
                    ).show()
                    true
                }
                MENU_PRIVACY -> {
                    binding.btnShield.performClick()
                    true
                }
                MENU_EXIT_WIPE -> {
                    tabManager.destroyAllOnExit()
                    finishAndRemoveTask()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun openBookmarksDialog() {
        BookmarksDialog.show(
            context = this,
            store = bookmarkStore,
            onOpenUrl = { url ->
                tabManager.loadInputInActiveTab(url)
            },
            onChanged = {
                tabManager.refreshHomeIfActive()
                tabManager.activeTab?.let { syncUiWithTab(it) }
            }
        )
    }

    private fun openFindBar() {
        isFindBarOpen = true
        binding.findBar.visibility = View.VISIBLE
        binding.tvFindCount.text = "0/0"
        binding.etFindQuery.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(binding.etFindQuery, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun closeFindBar() {
        if (!isFindBarOpen) return
        isFindBarOpen = false
        binding.findBar.visibility = View.GONE
        binding.etFindQuery.setText("")
        hideKeyboard(binding.etFindQuery)
        tabManager.activeTab?.webView?.clearMatches()
    }

    private fun performFindInPage(query: String) {
        val webView = tabManager.activeTab?.webView ?: return
        if (query.isEmpty()) {
            webView.clearMatches()
            binding.tvFindCount.text = "0/0"
            return
        }
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            val shownIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
            binding.tvFindCount.text = "$shownIndex/$numberOfMatches"
        }
        webView.findAllAsync(query)
    }

    private fun syncUiWithTab(tab: BrowserTab) {
        if (!binding.etUrl.hasFocus()) {
            binding.etUrl.setText(if (tab.isHomePage) "" else tab.currentUrl)
        }
        binding.ivHttpsLock.setImageResource(
            if (tab.isHomePage || tab.isSecureHttps) R.drawable.ic_lock else R.drawable.ic_lock_open
        )
        updateBlockedBadge(tab.blockedCount)

        val isSaved = !tab.isHomePage && bookmarkStore.isBookmarked(tab.currentUrl)
        binding.btnBookmark.setImageResource(
            if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline
        )

        binding.btnBack.alpha = if (tab.webView.canGoBack() || !tab.isHomePage) 1.0f else 0.35f
        binding.btnForward.alpha = if (tab.webView.canGoForward()) 1.0f else 0.35f
        binding.tvTabCount.text = tabManager.tabCount.toString()
    }

    private fun updateBlockedBadge(count: Int) {
        if (count > 0) {
            binding.tvBlockedBadge.visibility = View.VISIBLE
            binding.tvBlockedBadge.text = if (count > 99) "99+" else count.toString()
        } else {
            binding.tvBlockedBadge.visibility = View.GONE
        }
    }

    private fun applyAntiScreenshotFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun extractIntentUrl(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString
            if (!data.isNullOrBlank() && (data.startsWith("http://", true) || data.startsWith("https://", true))) {
                return data
            }
        }
        return null
    }

    companion object {
        private const val MENU_NEW_TAB = 1
        private const val MENU_FIND = 2
        private const val MENU_BOOKMARKS = 3
        private const val MENU_COPY_URL = 4
        private const val MENU_DESKTOP = 5
        private const val MENU_JS = 6
        private const val MENU_PRIVACY = 7
        private const val MENU_EXIT_WIPE = 8
    }
}
