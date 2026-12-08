package ir.azan.watch

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text
import java.time.Instant
import java.time.ZoneId

class AlertActivity : ComponentActivity() {
    private fun dismiss() {
        stopService(Intent(this, AzanService::class.java)) // stops the sound and removes its notification
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prayer = Prayer.values()[intent.getIntExtra("p", 0)]
        val time = Instant.ofEpochMilli(intent.getLongExtra("t", System.currentTimeMillis()))
            .atZone(ZoneId.systemDefault())

        setContent {
            Screen(R.drawable.bg_alert) {
                Label("وقت اذان است", 85f, 36f, 280f, 40f, 18f, FontWeight.Bold)
                Label(prayer.fa, 85f, 76f, 280f, 50f, 34f)
                Label(time.hhmm(), 85f, 126f, 280f, 60f, 44f)

                // pair is 160 + 10 + 120 = 290 wide, centered: starts at x = 80
                Pill(250f, 210f, 120f, 60f, 30f, BlueBtn, Modifier.clickable { dismiss() }) {
                    Text("توقف", color = Color.White, fontSize = (22 * k).sp, fontFamily = Vazir)
                }
                Pill(80f, 210f, 160f, 60f, 30f, Color.White.copy(alpha = 0.9f), Modifier.clickable {
                    // snooze: re-ring in 5 minutes, then the normal chain resumes
                    Alarms.setAt(this@AlertActivity, System.currentTimeMillis() + 5 * 60_000, prayer)
                    dismiss()
                }) {
                    Text("یادآوری بعدی", color = Navy, fontSize = (18 * k).sp, fontFamily = Vazir)
                }
            }
        }
    }
}
