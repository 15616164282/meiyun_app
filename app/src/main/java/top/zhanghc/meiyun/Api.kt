package top.zhanghc.meiyun

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

class Api {
    private val http = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    var token: String? = null

    fun login(email: String, password: String): String {
        val data = post("/v1/auth/login", mapOf("email" to email, "password" to password))
        return data.get("token").asString
    }

    fun register(email: String, password: String, invite: String) {
        post(
            "/v1/auth/register",
            mapOf(
                "email" to email,
                "password" to password,
                "invite" to invite,
                "code" to "",
                "cf_token" to "",
            ),
        )
    }

    fun user(): UserInfo = get("/v1/public/user/info")

    fun subscriptions(): List<UserSub> {
        val data = getObject("/v1/public/user/subscribe")
        return gson.fromJson<List<UserSub>>(data.getAsJsonArray("list"), object : TypeToken<List<UserSub>>() {}.type)
            ?: emptyList()
    }

    fun plans(): List<Plan> {
        val data = getObject("/v1/public/subscribe/list")
        return gson.fromJson<List<Plan>>(data.getAsJsonArray("list"), object : TypeToken<List<Plan>>() {}.type)
            ?: emptyList()
    }

    fun payments(): List<PayMethod> {
        val data = getObject("/v1/public/portal/payment-method")
        return gson.fromJson<List<PayMethod>>(data.getAsJsonArray("list"), object : TypeToken<List<PayMethod>>() {}.type)
            ?: emptyList()
    }

    fun announcements(page: Int = 1): List<Announcement> {
        val data = getObject("/v1/public/announcement/list?page=$page&size=20")
        val array = data.getAsJsonArray("announcements") ?: data.getAsJsonArray("list") ?: return emptyList()
        return gson.fromJson<List<Announcement>>(array, object : TypeToken<List<Announcement>>() {}.type)
            ?: emptyList()
    }

    fun tickets(): List<Ticket> {
        val data = getObject("/v1/public/ticket/list?page=1&size=30")
        return gson.fromJson(data.getAsJsonArray("list"), Array<Ticket>::class.java)?.toList().orEmpty()
    }

    fun submit(title: String, description: String) {
        post("/v1/public/ticket/", mapOf("title" to title, "description" to description))
    }

    fun orders(page: Int = 1): List<OrderRow> {
        val data = getObject("/v1/public/order/list?page=$page&size=20")
        return gson.fromJson<List<OrderRow>>(data.getAsJsonArray("list"), object : TypeToken<List<OrderRow>>() {}.type)
            ?: emptyList()
    }

    fun quote(subscribeId: Long, quantity: Int, payment: Long, coupon: String): Quote {
        return gson.fromJson(
            post(
                "/v1/public/order/pre",
                mapOf(
                    "subscribe_id" to subscribeId,
                    "quantity" to quantity,
                    "payment" to payment,
                    "coupon" to coupon,
                ),
            ),
            Quote::class.java,
        )
    }

    fun purchase(subscribeId: Long, quantity: Int, payment: Long, coupon: String): String {
        val data = post(
            "/v1/public/order/purchase",
            mapOf(
                "subscribe_id" to subscribeId,
                "quantity" to quantity,
                "payment" to payment,
                "coupon" to coupon,
            ),
        )
        return data.get("order_no").asString
    }

    fun renew(userSubscribeId: Long, quantity: Int, payment: Long): String {
        val data = post(
            "/v1/public/order/renewal",
            mapOf(
                "user_subscribe_id" to userSubscribeId,
                "quantity" to quantity,
                "payment" to payment,
                "coupon" to "",
            ),
        )
        return data.get("order_no").asString
    }

    fun resetTraffic(userSubscribeId: Long, payment: Long): String {
        val data = post(
            "/v1/public/order/reset",
            mapOf("user_subscribe_id" to userSubscribeId, "payment" to payment),
        )
        return data.get("order_no").asString
    }

    fun checkout(orderNo: String): Checkout {
        return gson.fromJson(
            post(
                "/v1/public/portal/order/checkout",
                mapOf("orderNo" to orderNo, "returnUrl" to "https://user.zhanghc.top/dashboard"),
            ),
            Checkout::class.java,
        )
    }

    fun order(orderNo: String): OrderRow = get("/v1/public/order/detail?order_no=$orderNo")

    fun close(orderNo: String) {
        post("/v1/public/order/close", mapOf("orderNo" to orderNo))
    }

    fun changePassword(password: String) {
        call("PUT", "/v1/public/user/password", mapOf("password" to password))
    }

    private inline fun <reified T> get(path: String): T {
        val data = getObject(path)
        return gson.fromJson(data, T::class.java)
    }

    private fun getObject(path: String): JsonObject = call("GET", path, null)

    private fun post(path: String, body: Any): JsonObject = call("POST", path, body)

    private fun call(method: String, path: String, body: Any?): JsonObject {
        val builder = Request.Builder().url(BASE + path)
        token?.let { builder.header("Authorization", it) }
        if (method == "GET") {
            builder.get()
        } else {
            builder.method(method, gson.toJson(body).toRequestBody(jsonType))
        }
        val response = http.newCall(builder.build()).execute()
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful && !text.trim().startsWith("{")) {
            throw ApiException("网络错误 ${response.code}")
        }
        val root = gson.fromJson(text, JsonObject::class.java)
            ?: throw ApiException("服务器没有返回内容")
        val code = root.get("code")?.asInt ?: response.code
        if (code != 200) {
            throw ApiException(root.get("msg")?.asString ?: "请求失败")
        }
        return root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
    }

    companion object {
        const val BASE = "https://api.zhanghc.top"
        const val SUBSCRIBE_PAGE = "https://user.zhanghc.top/api/subscribe?token="
    }
}

data class Ticket(val title: String = "", val description: String = "", val status: Int = 0)
