package top.zhanghc.meiyun

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

sealed class Page {
    data object Login : Page()
    data object Register : Page()
    data object Home : Page()
    data object Plans : Page()
    data object Orders : Page()
    data object Support : Page()
    data object News : Page()
    data object Password : Page()
    data class Cashier(val orderNo: String) : Page()
}

class MeiYunModel(
    private val api: Api,
    private val prefs: SharedPreferences,
) : ViewModel() {
    var page by mutableStateOf<Page>(Page.Login)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var user by mutableStateOf<UserInfo?>(null)
    var subs by mutableStateOf<List<UserSub>>(emptyList())
    var plans by mutableStateOf<List<Plan>>(emptyList())
    var payments by mutableStateOf<List<PayMethod>>(emptyList())
    var orders by mutableStateOf<List<OrderRow>>(emptyList())
    var news by mutableStateOf<List<Announcement>>(emptyList())
    var tickets by mutableStateOf<List<Ticket>>(emptyList())
    var subject by mutableStateOf("")
    var description by mutableStateOf("")
    fun submitTicket() = launch {
        io { api.submit(subject.trim(), description.trim()) }
        subject = ""
        description = ""
        notice = "工单已提交"
        tickets = io { api.tickets() }
    }

    var popup by mutableStateOf<Announcement?>(null)
    var quote by mutableStateOf<Quote?>(null)
    var checkout by mutableStateOf<Checkout?>(null)

    init {
        val saved = prefs.getString(KEY_TOKEN, null)
        if (!saved.isNullOrBlank()) {
            api.token = saved
            page = Page.Home
            refreshHome()
        }
    }

    fun login(email: String, password: String) = launch {
        val token = io { api.login(email.trim(), password) }
        saveToken(token)
        page = Page.Home
        loadHome()
    }

    fun register(email: String, password: String, invite: String) = launch {
        io { api.register(email.trim(), password, invite.trim()) }
        val token = io { api.login(email.trim(), password) }
        saveToken(token)
        page = Page.Home
        loadHome()
    }

    fun logout() {
        if (busy) return
        tickets = emptyList()
        news = emptyList()
        orders = emptyList()
        subject = ""
        description = ""
        notice = null
        error = null
        popup = null
        prefs.edit().remove(KEY_TOKEN).apply()
        api.token = null
        user = null
        subs = emptyList()
        page = Page.Login
    }

    fun open(next: Page) {
        error = null
        notice = null
        if (next !is Page.Cashier) checkout = null
        if (next != Page.Plans) quote = null
        page = next
        when (next) {
            Page.Home -> refreshHome()
            Page.Plans -> loadPlans()
            Page.Orders -> loadOrders()
            Page.Support -> launch { tickets = io { api.tickets() } }
            Page.News -> loadNews()
            is Page.Cashier -> {
                checkout = null
                startCheckout(next.orderNo)
            }
            else -> Unit
        }
    }

    fun refreshHome() = launch { loadHome() }

    fun dismissPopup(item: Announcement) {
        val seen = prefs.getStringSet(KEY_POPUP, emptySet()).orEmpty().toMutableSet()
        seen.add(item.id.toString())
        prefs.edit().putStringSet(KEY_POPUP, seen).apply()
        popup = null
    }

    fun loadPlans() = launch {
        plans = io { api.plans().filter { it.sell } }
        payments = io { api.payments() }
    }

    fun loadOrders() = launch { orders = io { api.orders() } }

    fun loadNews() = launch { news = io { api.announcements() } }

    fun preview(subscribeId: Long, quantity: Int, payment: Long, coupon: String) = launch {
        quote = io { api.quote(subscribeId, quantity, payment, coupon) }
    }

    fun buy(subscribeId: Long, quantity: Int, payment: Long, coupon: String) = launch {
        val orderNo = io { api.purchase(subscribeId, quantity, payment, coupon) }
        pay(orderNo)
    }

    fun renew(userSubscribeId: Long, quantity: Int, payment: Long) = launch {
        val orderNo = io { api.renew(userSubscribeId, quantity, payment) }
        pay(orderNo)
    }

    fun reset(userSubscribeId: Long, payment: Long) = launch {
        val orderNo = io { api.resetTraffic(userSubscribeId, payment) }
        pay(orderNo)
    }

    fun startCheckout(orderNo: String) = launch { pay(orderNo) }

    fun confirmPaid(orderNo: String) = launch {
        var row = io { api.order(orderNo) }
        for (attempt in 1..3) {
            if (row.status != 1 || page != Page.Cashier(orderNo)) break
            kotlinx.coroutines.delay(1800)
            row = io { api.order(orderNo) }
        }
        if (page != Page.Cashier(orderNo)) return@launch
        if (row.status == 2 || row.status == 5) {
            notice = "支付成功"
            page = Page.Home
            loadHome()
        } else {
            error = "订单还是${orderStatus(row.status)}"
        }
    }

    fun closeOrder(orderNo: String) = launch {
        io { api.close(orderNo) }
        orders = io { api.orders() }
        notice = "订单已关闭"
        page = Page.Orders
    }

    fun changePassword(password: String) = launch {
        io { api.changePassword(password) }
        notice = "密码已更新"
        page = Page.Home
    }

    private suspend fun loadHome() {
        user = io { api.user() }
        subs = io { api.subscriptions() }
        news = io { api.announcements() }
        payments = io { api.payments() }
        val seen = prefs.getStringSet(KEY_POPUP, emptySet()).orEmpty()
        popup = news.firstOrNull { it.popup && it.id.toString() !in seen }
    }

    private suspend fun pay(orderNo: String) {
        val result = io { api.checkout(orderNo) }
        checkout = result
        if (result.type == "balance") {
            notice = "已用余额支付"
            page = Page.Home
            loadHome()
        } else {
            page = Page.Cashier(orderNo)
        }
    }

    private fun saveToken(token: String) {
        api.token = token
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    private fun launch(block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (err: ApiException) {
                error = err.message
            } catch (err: Exception) {
                error = err.message ?: "网络失败"
            } finally {
                busy = false
            }
        }
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    companion object {
        private const val KEY_TOKEN = "token"
        private const val KEY_POPUP = "popup_seen"
    }

    class Factory(
        private val api: Api,
        private val prefs: SharedPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MeiYunModel(api, prefs) as T
    }
}

fun fen(value: Long): String = String.format(Locale.US, "%.2f", value / 100.0)

fun trafficText(bytes: Long, unlimitedWhenZero: Boolean = false): String {
    if (bytes <= 0L) return if (unlimitedWhenZero) "无限制" else "0"
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    return if (gb >= 1) String.format(Locale.US, "%.2f GB", gb) else String.format(Locale.US, "%.0f MB", bytes / 1024.0 / 1024.0)
}

fun orderStatus(status: Int): String = when (status) {
    1 -> "待支付"
    2 -> "已支付"
    3 -> "已取消"
    4 -> "已关闭"
    5 -> "已完成"
    else -> "未知"
}

fun orderType(type: Int): String = when (type) {
    1 -> "新购"
    2 -> "续费"
    3 -> "重置流量"
    4 -> "充值"
    else -> "订单"
}

fun unitLabel(unit: String): String = when (unit) {
    "Month" -> "月"
    "Year" -> "年"
    "Day" -> "天"
    "Hour" -> "小时"
    else -> unit
}
