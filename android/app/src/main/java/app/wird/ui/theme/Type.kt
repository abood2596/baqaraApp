package app.wird.ui.theme

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.wird.R

/** للعناوين والأرقام. */
val Alexandria = FontFamily(
    Font(R.font.alexandria_400, FontWeight.Normal),
    Font(R.font.alexandria_600, FontWeight.SemiBold),
    Font(R.font.alexandria_800, FontWeight.ExtraBold),
    Font(R.font.alexandria_900, FontWeight.Black),
)

/** للنصوص. */
val PlexArabic = FontFamily(
    Font(R.font.plex_arabic_400, FontWeight.Normal),
    Font(R.font.plex_arabic_500, FontWeight.Medium),
    Font(R.font.plex_arabic_600, FontWeight.SemiBold),
    Font(R.font.plex_arabic_700, FontWeight.Bold),
)

/** للآيات والأحاديث. */
val Amiri = FontFamily(
    Font(R.font.amiri_400, FontWeight.Normal),
    Font(R.font.amiri_700, FontWeight.Bold),
)

private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
private val noPad = PlatformTextStyle(includeFontPadding = false)

object WirdType {
    /** الرقم العملاق في رأس الشاشات. */
    val giant = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.Black, fontSize = 168.sp,
        lineHeight = 150.sp, letterSpacing = (-0.05).em, lineHeightStyle = tight, platformStyle = noPad,
    )
    val shout = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.Black, fontSize = 124.sp,
        lineHeight = 116.sp, letterSpacing = (-0.04).em, lineHeightStyle = tight, platformStyle = noPad,
    )
    val stepper = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.Black, fontSize = 88.sp,
        lineHeight = 84.sp, letterSpacing = (-0.04).em, lineHeightStyle = tight, platformStyle = noPad,
    )
    val stat = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp,
        lineHeight = 36.sp, lineHeightStyle = tight, platformStyle = noPad,
    )
    val statSmall = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp,
        lineHeight = 26.sp, lineHeightStyle = tight, platformStyle = noPad,
    )
    val value = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.Bold, fontSize = 20.sp,
        lineHeight = 24.sp, platformStyle = noPad,
    )
    val logo = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp,
        letterSpacing = (-0.02).em, platformStyle = noPad,
    )
    val section = TextStyle(
        fontFamily = Alexandria, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
        lineHeight = 28.sp, platformStyle = noPad,
    )
    val title = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 26.sp)
    val body = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 24.sp)
    val bodyRegular = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 25.sp)
    val small = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    val note = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 22.sp)
    val quran = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 42.sp)
}
