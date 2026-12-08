package ir.azan.watch

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import java.time.ZonedDateTime

/** Shows the next azan on any watch face with a complication slot. Refreshes every 5 min (manifest). */
class AzanComplicationService : SuspendingComplicationDataSourceService() {

    private fun data(type: ComplicationType, name: String, time: String): ComplicationData? {
        val t = PlainComplicationText.Builder(time).build()
        val title = PlainComplicationText.Builder(name).build()
        return when (type) {
            ComplicationType.SHORT_TEXT ->
                ShortTextComplicationData.Builder(t, ComplicationText.EMPTY).setTitle(title).build()
            ComplicationType.LONG_TEXT ->
                LongTextComplicationData.Builder(
                    PlainComplicationText.Builder("اذان $name $time").build(), ComplicationText.EMPTY
                ).build()
            else -> null
        }
    }

    override fun getPreviewData(type: ComplicationType) = data(type, "ظهر", "۱۲:۳۰".fa())

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val n = nextAzan(Prefs(this).city, ZonedDateTime.now())
        return data(request.complicationType, n.prayer.fa, n.time.hhmm())
    }
}
