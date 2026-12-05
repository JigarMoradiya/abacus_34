package com.jigar.me.ui.view.other

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.jigar.me.ui.view.home.theme.MyApplicationTheme
import com.jigar.me.ui.view.other.contactus.ContactUsScreen
import com.jigar.me.utils.AppConstants
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ContactUsActivity : AppCompatActivity() {

    companion object {
        fun intent(context: Context, type: String) =
            Intent(context, ContactUsActivity::class.java).putExtra(AppConstants.extras_Comman.type, type)

        fun getInstance(context: Context?, type: String) {
            Intent(context, ContactUsActivity::class.java).apply {
                putExtra(AppConstants.extras_Comman.type, type)
                context?.startActivity(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            MyApplicationTheme {
                ContactUsScreen(onFinish = { requestSent ->
                    // a delete request was sent: the Parent page logs out (see MyAccountRoute)
                    if (requestSent) setResult(RESULT_OK)
                    finish()
                })
            }
        }
    }
}
