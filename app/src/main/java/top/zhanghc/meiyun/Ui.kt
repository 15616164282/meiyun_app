package top.zhanghc.meiyun

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Teal = Color(0xFF0F766E)

@Composable
fun MeiYunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(primary = Teal),
        content = content,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun MeiYunRoot(model: MeiYunModel) {
    val page = model.page
    if (page == Page.Login || page == Page.Register) {
        AuthScreen(model)
        return
    }
    BackHandler { model.open(Page.Home) }
    val title = when (page) {
        Page.Home -> "MeiYun"
        Page.Plans -> "购买订阅"
        Page.Orders -> "订单"
        Page.News -> "公告"
        Page.Password -> "修改密码"
        is Page.Cashier -> "支付"
        else -> "MeiYun"
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (page != Page.Home) {
                        TextButton(onClick = { model.open(Page.Home) }) { Text("返回") }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            model.notice?.let { Text(it, color = Teal) }
            model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (model.busy) {
                CircularProgressIndicator(Modifier.padding(vertical = 8.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    Page.Home -> HomeScreen(model)
                    Page.Plans -> PlansScreen(model)
                    Page.Orders -> OrdersScreen(model)
                    Page.News -> NewsScreen(model)
                    Page.Password -> PasswordScreen(model)
                    is Page.Cashier -> CashierScreen(model, page.orderNo)
                    else -> Unit
                }
            }
        }
    }
    model.popup?.let { item ->
        AlertDialog(
            onDismissRequest = { model.dismissPopup(item) },
            title = { Text(item.title) },
            text = { Text(plainText(item.content)) },
            confirmButton = {
                TextButton(onClick = { model.dismissPopup(item) }) { Text("知道了") }
            },
        )
    }
}

@Composable
private fun AuthScreen(model: MeiYunModel) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    val register = model.page == Page.Register
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("MeiYun", style = MaterialTheme.typography.headlineMedium, color = Teal)
        Text(if (register) "注册" else "登录")
        OutlinedTextField(email, { email = it }, label = { Text("邮箱") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("密码") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        if (register) {
            OutlinedTextField(invite, { invite = it }, label = { Text("邀请码，可留空") }, modifier = Modifier.fillMaxWidth())
        }
        model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                if (register) model.register(email, password, invite) else model.login(email, password)
            },
            enabled = !model.busy && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (register) "注册并登录" else "登录") }
        TextButton(onClick = { model.open(if (register) Page.Login else Page.Register) }) {
            Text(if (register) "已有账号，去登录" else "没有账号，去注册")
        }
    }
}

@Composable
private fun HomeScreen(model: MeiYunModel) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val info = model.user
        if (info != null) {
            Text("余额 ${fen(info.balance)} 元　赠金 ${fen(info.gift_amount)} 元　佣金 ${fen(info.commission)} 元")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { model.open(Page.Plans) }) { Text("购买") }
            TextButton(onClick = { model.open(Page.Orders) }) { Text("订单") }
            TextButton(onClick = { model.open(Page.News) }) { Text("公告") }
            TextButton(onClick = { model.open(Page.Password) }) { Text("密码") }
        }
        Text("一键连接下一版再接。现在购买和公告都在这个安装包里，订阅地址仍可先复制到现有客户端。")
        if (model.subs.isEmpty()) {
            Text("还没有订阅")
        }
        model.subs.forEach { sub ->
            SubCard(sub, model, context)
        }
        TextButton(onClick = { model.logout() }) { Text("退出登录") }
    }
}

@Composable
private fun SubCard(sub: UserSub, model: MeiYunModel, context: Context) {
    var renewOpen by remember { mutableStateOf(false) }
    var resetOpen by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(sub.subscribe?.name ?: "订阅", style = MaterialTheme.typography.titleMedium)
            Text("已用 ${trafficText(sub.download + sub.upload)}")
            Text("总流量 ${trafficText(sub.traffic, unlimitedWhenZero = true)}")
            Text("到期 ${expireText(sub.expire_time)}")
            Row {
                TextButton(onClick = { renewOpen = true }, enabled = !model.busy) { Text("续订") }
                TextButton(onClick = { resetOpen = true }, enabled = !model.busy) { Text("重置流量") }
            }
            var copied by remember { mutableStateOf(false) }
            TextButton(onClick = {
                val url = Api.SUBSCRIBE_PAGE + sub.token
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("subscribe", url))
                copied = true
            }) { Text(if (copied) "订阅地址已复制" else "复制订阅地址") }
        }
    }
    if (renewOpen) {
        PayPicker(
            title = "续订 ${sub.subscribe?.name ?: ""}",
            payments = model.payments,
            onDismiss = { renewOpen = false },
            onConfirm = { quantity, payment ->
                renewOpen = false
                model.renew(sub.id, quantity, payment)
            },
        )
    }
    if (resetOpen) {
        PayPicker(
            title = "重置流量",
            payments = model.payments,
            showQuantity = false,
            onDismiss = { resetOpen = false },
            onConfirm = { _, payment ->
                resetOpen = false
                model.reset(sub.id, payment)
            },
        )
    }
}

@Composable
private fun PlansScreen(model: MeiYunModel) {
    var selected by remember { mutableStateOf<Plan?>(null) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(model.plans, key = { it.id }) { plan ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium)
                    Text("￥${fen(plan.unit_price)} / ${unitLabel(plan.unit_time)}")
                    Text("流量 ${trafficText(plan.traffic, unlimitedWhenZero = true)}")
                    if (plan.description.isNotBlank()) Text(plan.description)
                    Button(onClick = { selected = plan }) { Text("购买") }
                }
            }
        }
    }
    selected?.let { plan ->
        BuyDialog(plan, model) { selected = null }
    }
}

@Composable
private fun BuyDialog(plan: Plan, model: MeiYunModel, onDismiss: () -> Unit) {
    var quantity by remember { mutableIntStateOf(1) }
    var payment by remember { mutableLongStateOf(model.payments.firstOrNull()?.id ?: -1L) }
    var coupon by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(plan.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("时长")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 6, 12).forEach { count ->
                        FilterChip(
                            selected = quantity == count,
                            onClick = { quantity = count },
                            label = { Text("$count${unitLabel(plan.unit_time)}") },
                        )
                    }
                }
                Text("支付方式")
                model.payments.forEach { method ->
                    FilterChip(
                        selected = payment == method.id,
                        onClick = { payment = method.id },
                        label = { Text(method.name) },
                    )
                }
                OutlinedTextField(coupon, { coupon = it }, label = { Text("优惠券") })
                TextButton(onClick = { model.preview(plan.id, quantity, payment, coupon) }) { Text("查看价格") }
                model.quote?.let { quote ->
                    Text("应付 ${fen(quote.amount)} 元，优惠 ${fen(quote.discount + quote.coupon_discount)}，赠金 ${fen(quote.gift_amount)}")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    model.buy(plan.id, quantity, payment, coupon)
                    onDismiss()
                },
                enabled = !model.busy,
            ) { Text("提交订单") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun PayPicker(
    title: String,
    payments: List<PayMethod>,
    showQuantity: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Int, payment: Long) -> Unit,
) {
    var quantity by remember { mutableIntStateOf(1) }
    var payment by remember { mutableLongStateOf(payments.firstOrNull()?.id ?: -1L) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (showQuantity) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 3, 6, 12).forEach { count ->
                            FilterChip(selected = quantity == count, onClick = { quantity = count }, label = { Text("$count") })
                        }
                    }
                }
                payments.forEach { method ->
                    FilterChip(
                        selected = payment == method.id,
                        onClick = { payment = method.id },
                        label = { Text(method.name) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(quantity, payment) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun OrdersScreen(model: MeiYunModel) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(model.orders, key = { it.order_no }) { order ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${orderType(order.type)} ${order.subscribe?.name.orEmpty()}")
                    Text("${fen(order.amount)} 元　${orderStatus(order.status)}")
                    Text(order.order_no, style = MaterialTheme.typography.bodySmall)
                    if (order.status == 1) {
                        Row {
                            TextButton(onClick = { model.open(Page.Cashier(order.order_no)) }) { Text("去支付") }
                            TextButton(onClick = { model.closeOrder(order.order_no) }) { Text("关闭") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsScreen(model: MeiYunModel) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(model.news, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(plainText(item.content))
                }
            }
        }
    }
}

@Composable
private fun PasswordScreen(model: MeiYunModel) {
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("新密码") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            again,
            { again = it },
            label = { Text("再输入一次") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { model.changePassword(password) },
            enabled = password.length >= 6 && password == again && !model.busy,
        ) { Text("保存") }
        if (password.isNotBlank() && password != again) Text("两次密码不一致")
    }
}

@Composable
private fun CashierScreen(model: MeiYunModel, orderNo: String) {
    val context = LocalContext.current
    val result = model.checkout
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("订单 $orderNo")
        when (result?.type) {
            "url" -> {
                Text("微信支付和支付宝会打开现在的收银台。付完后回到这里点下面的按钮。")
                if (result.checkout_url.isNotBlank()) {
                    Button(onClick = {
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(result.checkout_url))
                    }) { Text("打开支付页面") }
                }
            }
            "qr" -> Text("请用另一台手机扫描这个内容完成支付：\n${result.checkout_url}")
            null -> Text("正在创建支付")
            else -> Text("支付方式 ${result.type}")
        }
        Button(onClick = { model.confirmPaid(orderNo) }, enabled = !model.busy) { Text("我已支付") }
        TextButton(onClick = { model.closeOrder(orderNo) }) { Text("关闭订单") }
    }
}

private fun expireText(raw: Long): String {
    if (raw <= 0L) return "无限制"
    val ms = if (raw < 10_000_000_000L) raw * 1000 else raw
    val days = (ms - System.currentTimeMillis()) / 86_400_000.0
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ms))
    if (days < 0) return "$date（已到期）"
    return "$date（${String.format(Locale.US, "%.0f", days)} 天）"
}

private fun plainText(value: String): String {
    return value
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .trim()
}
