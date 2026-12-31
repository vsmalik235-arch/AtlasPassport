package com.atlaspassport.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.atlaspassport.app.R
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.SpecialtyType

object VectorBitmapHelper {
    @DrawableRes
    fun poiDrawableRes(category: PoiCategory): Int = when (category) {
        PoiCategory.SHOP -> R.drawable.ic_poi_shop
        PoiCategory.RESTAURANT -> R.drawable.ic_poi_restaurant
        PoiCategory.HOTEL -> R.drawable.ic_poi_hotel
        PoiCategory.LODGE -> R.drawable.ic_poi_lodge
        PoiCategory.CAMP -> R.drawable.ic_poi_camp
        PoiCategory.MONUMENT -> R.drawable.ic_poi_monument
    }

    @DrawableRes
    fun stampEmblemRes(type: SpecialtyType): Int = when (type) {
        SpecialtyType.TEMPLE -> R.drawable.ic_stamp_temple
        SpecialtyType.CITY_SKYLINE -> R.drawable.ic_stamp_skyline
        SpecialtyType.CULINARY -> R.drawable.ic_stamp_culinary
        SpecialtyType.MOUNTAIN -> R.drawable.ic_stamp_mountain
        SpecialtyType.ARCHITECTURE -> R.drawable.ic_stamp_architecture
        SpecialtyType.COASTAL -> R.drawable.ic_stamp_coastal
        SpecialtyType.TEA_COFFEE -> R.drawable.ic_stamp_tea_coffee
        SpecialtyType.ARTISAN -> R.drawable.ic_stamp_artisan
        SpecialtyType.WILDLIFE -> R.drawable.ic_stamp_wildlife
        SpecialtyType.COMPASS -> R.drawable.ic_stamp_compass
    }

    @DrawableRes
    fun stampEmblemResByName(name: String): Int = when (name) {
        "ic_stamp_temple" -> R.drawable.ic_stamp_temple
        "ic_stamp_skyline" -> R.drawable.ic_stamp_skyline
        "ic_stamp_culinary" -> R.drawable.ic_stamp_culinary
        "ic_stamp_mountain" -> R.drawable.ic_stamp_mountain
        "ic_stamp_architecture" -> R.drawable.ic_stamp_architecture
        "ic_stamp_coastal" -> R.drawable.ic_stamp_coastal
        "ic_stamp_tea_coffee" -> R.drawable.ic_stamp_tea_coffee
        "ic_stamp_artisan" -> R.drawable.ic_stamp_artisan
        "ic_stamp_wildlife" -> R.drawable.ic_stamp_wildlife
        else -> R.drawable.ic_stamp_compass
    }

    fun renderBitmap(
        context: Context,
        @DrawableRes drawableRes: Int,
        sizePx: Int = 96,
        tintColor: Int? = null
    ): Bitmap {
        val drawable = requireNotNull(ContextCompat.getDrawable(context, drawableRes)?.mutate()) {
            "Drawable resource $drawableRes could not be loaded"
        }
        if (tintColor != null) {
            drawable.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
