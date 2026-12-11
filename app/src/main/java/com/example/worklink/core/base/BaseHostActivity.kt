package com.example.worklink.core.base

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.ext.toast
import com.example.worklink.core.nav.NavTab
import com.example.worklink.core.nav.Role
import com.example.worklink.core.nav.RoleTabs
import com.example.worklink.core.ui.ChatFab
import com.example.worklink.core.ui.WorklinkBottomNav

/**
 * Khung chính của mỗi vai trò: vùng nội dung + nút chat + thanh điều hướng dưới.
 * Mỗi tab là một Fragment, được giữ lại khi chuyển tab (ẩn/hiện, không tạo lại).
 *
 * Cách dùng: kế thừa, khai báo [role] và trả về Fragment cho từng tab trong [createFragment].
 */
abstract class BaseHostActivity : BaseActivity() {

    protected abstract val role: Role

    protected abstract fun createFragment(tab: NavTab): Fragment

    /** Bấm nút chat nổi. Mặc định chưa làm gì. */
    protected open fun onChatClick() = Unit

    protected lateinit var bottomNav: WorklinkBottomNav
        private set
    protected lateinit var chatFab: ChatFab
        private set

    private var currentTabId = View.NO_ID
    private var firstTabId = View.NO_ID

    /** Chỉ bật khi đang ở tab khác tab đầu: Back sẽ về tab đầu. Ở tab đầu thì tắt để Back thoát như thường. */
    private val backToFirstTab = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            bottomNav.select(firstTabId)
        }
    }

    /** D2: Android 13+ phải xin quyền POST_NOTIFICATIONS lúc chạy để hiện thông báo nhắc lịch. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) toast(R.string.permission_notification_denied)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_role_host)
        askNotificationPermissionOnce()

        bottomNav = findViewById(R.id.bottom_nav)
        chatFab = findViewById(R.id.chat_fab)

        val tabs = RoleTabs.of(role)
        firstTabId = tabs.first().id
        currentTabId = savedInstanceState?.getInt(KEY_TAB_ID, tabs.first().id) ?: tabs.first().id

        bottomNav.activeColor = ContextCompat.getColor(this, role.navActiveColor)
        bottomNav.inactiveColor = ContextCompat.getColor(this, role.navInactiveColor)
        bottomNav.setTabs(tabs, currentTabId)
        bottomNav.onTabSelected = { showTab(it) }

        chatFab.isVisible = role.hasChatFab
        chatFab.setOnClickListener { onChatClick() }

        onBackPressedDispatcher.addCallback(this, backToFirstTab)
        backToFirstTab.isEnabled = currentTabId != firstTabId

        if (savedInstanceState == null) showTab(tabs.first())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB_ID, currentTabId)
    }

    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = appContainer.preferences
        if (prefs.notificationPermissionAsked || appContainer.systemNotifications.canPost()) return
        prefs.notificationPermissionAsked = true
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Chuyển tab bằng code (ví dụ sau khi đăng tin xong thì về tab Bài đăng). */
    protected fun selectTab(tabId: Int) = bottomNav.select(tabId)

    private fun showTab(tab: NavTab) {
        val fm = supportFragmentManager
        val target = fm.findFragmentByTag(tagOf(tab.id)) ?: createFragment(tab)
        val transaction = fm.beginTransaction().setReorderingAllowed(true)
        fm.fragments
            .filter { it.isAdded && it !== target && it.tag?.startsWith(TAG_PREFIX) == true }
            .forEach { transaction.hide(it) }
        if (target.isAdded) {
            transaction.show(target)
        } else {
            transaction.add(R.id.host_container, target, tagOf(tab.id))
        }
        transaction.commit()
        currentTabId = tab.id
        backToFirstTab.isEnabled = tab.id != firstTabId
    }

    private fun tagOf(tabId: Int) = "$TAG_PREFIX$tabId"

    private companion object {
        const val KEY_TAB_ID = "worklink.host.tab_id"
        const val TAG_PREFIX = "worklink_tab_"
    }
}
