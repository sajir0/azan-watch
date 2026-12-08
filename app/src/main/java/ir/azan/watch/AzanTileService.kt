package ir.azan.watch

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.time.ZonedDateTime

class AzanTileService : TileService() {

    override fun onTileRequest(req: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val k = req.deviceConfiguration.screenWidthDp / 450f
        val now = ZonedDateTime.now()
        val next = nextAzan(Prefs(this).city, now)

        fun text(s: String, size: Float, color: Int) = LayoutElementBuilders.Text.Builder()
            .setText(s)
            .setMaxLines(2)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(size * k)).setColor(argb(color))
                    .setWeight(LayoutElementBuilders.FontWeightProp.Builder()
                        .setValue(LayoutElementBuilders.FONT_WEIGHT_BOLD).build())
                    .build()
            ).build()

        fun filled(color: Int, radius: Float) = ModifiersBuilders.Background.Builder()
            .setColor(argb(color))
            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(radius * k)).build())
            .build()

        val pill = Box.Builder()
            .setHeight(dp(28 * k))
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(filled(0xFFF1CB43.toInt(), 14f))
                    .setPadding(ModifiersBuilders.Padding.Builder()
                        .setStart(dp(12 * k)).setEnd(dp(12 * k)).build())
                    .build()
            )
            .addContent(text(remaining(now, next.time) + " مانده", 15f, 0xFF0A1424.toInt()))
            .build()

        val glass = Box.Builder()
            .setWidth(dp(260 * k)).setHeight(dp(190 * k))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                Column.Builder()
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(text("اذان ${next.prayer.fa}", 26f, 0xFFFFFFFF.toInt()))
                    .addContent(text(next.time.hhmm(), 66f, 0xFFFFFFFF.toInt()))
                    .addContent(pill)
                    .build()
            ).build()

        val open = ModifiersBuilders.Clickable.Builder().setId("all").setOnClick(
            ActionBuilders.LaunchAction.Builder().setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName).setClassName(MainActivity::class.java.name).build()
            ).build()
        ).build()

        val button = Box.Builder()
            .setWidth(dp(180 * k)).setHeight(dp(48 * k))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(filled(0xFF1D5FA8.toInt(), 24f)).setClickable(open).build()
            )
            .addContent(text("همه اوقات", 19f, 0xFFFFFFFF.toInt()))
            .build()

        val root = Box.Builder()
            .setWidth(expand()).setHeight(expand())
            .addContent(
                LayoutElementBuilders.Image.Builder().setResourceId("bg")
                    .setWidth(expand()).setHeight(expand())
                    .setContentScaleMode(LayoutElementBuilders.CONTENT_SCALE_MODE_CROP).build()
            )
            .addContent(
                Column.Builder()
                    .setWidth(expand()).setHeight(expand())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(32 * k)).build())
                    .addContent(glass)
                    .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(8 * k)).build())
                    .addContent(button)
                    .build()
            ).build()

        return Futures.immediateFuture(
            TileBuilders.Tile.Builder()
                .setResourcesVersion("1")
                .setFreshnessIntervalMillis(60_000)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(root))
                .build()
        )
    }

    override fun onTileResourcesRequest(
        req: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> = Futures.immediateFuture(
        ResourceBuilders.Resources.Builder().setVersion("1").addIdToImageMapping(
            "bg",
            ResourceBuilders.ImageResource.Builder().setAndroidResourceByResId(
                ResourceBuilders.AndroidImageResourceByResId.Builder()
                    .setResourceId(R.drawable.bg_tile).build()
            ).build()
        ).build()
    )
}
