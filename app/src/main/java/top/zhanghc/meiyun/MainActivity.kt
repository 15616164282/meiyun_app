package top.zhanghc.meiyun

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("meiyun", MODE_PRIVATE)
        val model = ViewModelProvider(this, MeiYunModel.Factory(Api(), prefs))[MeiYunModel::class.java]
        setContent {
            MeiYunTheme {
                MeiYunRoot(model)
            }
        }
    }
}
