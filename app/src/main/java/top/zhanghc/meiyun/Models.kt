package top.zhanghc.meiyun

data class UserInfo(
    val balance: Long = 0,
    val gift_amount: Long = 0,
    val commission: Long = 0,
    val refer_code: String = "",
)

data class PlanBrief(
    val name: String = "",
    val unit_price: Long = 0,
    val unit_time: String = "",
)

data class UserSub(
    val id: Long = 0,
    val subscribe_id: Long = 0,
    val expire_time: Long = 0,
    val traffic: Long = 0,
    val download: Long = 0,
    val upload: Long = 0,
    val token: String = "",
    val status: Int = 0,
    val subscribe: PlanBrief? = null,
)

data class Plan(
    val id: Long = 0,
    val name: String = "",
    val description: String = "",
    val unit_price: Long = 0,
    val unit_time: String = "",
    val traffic: Long = 0,
    val speed_limit: Long = 0,
    val sell: Boolean = true,
)

data class PayMethod(
    val id: Long = 0,
    val name: String = "",
    val platform: String = "",
)

data class Announcement(
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val pinned: Boolean = false,
    val popup: Boolean = false,
)

data class OrderSubscribe(val name: String = "")

data class OrderRow(
    val order_no: String = "",
    val type: Int = 0,
    val quantity: Int = 1,
    val amount: Long = 0,
    val status: Int = 0,
    val created_at: Long = 0,
    val subscribe: OrderSubscribe? = null,
)

data class Quote(
    val price: Long = 0,
    val amount: Long = 0,
    val discount: Long = 0,
    val gift_amount: Long = 0,
    val coupon_discount: Long = 0,
    val fee_amount: Long = 0,
)

data class Checkout(
    val type: String = "",
    val checkout_url: String = "",
)
