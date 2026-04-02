package com.zcy.newreader.ui.composable.text

import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.unit.dp
import com.zcy.newreader.data.BookBean
import com.zcy.newreader.data.BookChapter
import com.zcy.newreader.data.ParagraphCommentCount
import com.zcy.newreader.data.TextChar
import com.zcy.newreader.data.TextLine
import com.zcy.newreader.ext.dpToPx
import com.zcy.newreader.ext.screenWidth
import kotlin.collections.minus
import kotlin.collections.plus
import kotlin.collections.plusAssign
import kotlin.minus
import kotlin.plus
import kotlin.sequences.minus
import kotlin.sequences.plus
import kotlin.text.plus

val paragraphIndent: String = "　　"//段落缩进
val paddingStart = 24f.dpToPx()
val lineSpacing = 11f.dpToPx()
val paragraphSpacing = 18f.dpToPx().toInt()

fun String.splitChapter(withIndent: Boolean = true): MutableList<String> {
//    val content = string
    val mutableList = mutableListOf<String>()
    val paragraphs = split("\n")
    paragraphs.forEachIndexed { index, str ->
        var paragraph = str.trim {
            it.code <= 0x20 || it == '　'
        }
        val indent = if (withIndent) paragraphIndent else ""
        if (paragraph.isNotEmpty()) {
            paragraph = "$indent$paragraph"
        }
        mutableList.add(paragraph)
    }
    return mutableList
}

var contentTextPaint = TextPaint().apply {
    isAntiAlias = true
}

fun createTextLines(paragraphs: List<String>, chapter: BookBean): List<TextLine> {
    var lineTop = 8f.dpToPx().toInt()
    var baseLine = contentTextPaint.textSize + lineTop
    val result = mutableListOf<TextLine>()
    paragraphs.forEachIndexed { index, text ->
        if (text.isNotEmpty()) {
            val visibleWidth = screenWidth - (paddingStart * 2)
            val layout = StaticLayout.Builder.obtain(
                text,
                0,
                text.length,
                contentTextPaint,
                visibleWidth.toInt()
            ).build()
            val lineHeight = layout.getLineBottom(0) - layout.getLineTop(0) + lineSpacing.toInt()
            val lineCount = layout.lineCount
            for (lineIndex in 0 until lineCount) {
                val words =
                    text.substring(layout.getLineStart(lineIndex), layout.getLineEnd(lineIndex))

                val isLastLine = lineIndex == lineCount - 1
//                val paragraphCommentCount = if (isLastLine) {
//                    chapter.paragraphComment.find { it.paragraphIndex == index }?.run {
//                        val lineRight = layout.getLineRight(lineIndex) + BookConfig.paddingStart
//                        rect.set(lineRight, lineTop.f, lineRight + 28.dpf, (lineTop + lineHeight).f)
//                        if (!chapter.paragraphEndVisible) null else this
//                    }
//                } else null

                val chars =
                    textChars(lineIndex == lineCount - 1, words, visibleWidth, contentTextPaint)

                val textLine = TextLine(
                    lineTop,
                    lineTop + lineHeight,
                    if (isLastLine) layout.getLineRight(lineIndex) + paddingStart else screenWidth - paddingStart,
                    isLastLine,
                    words,
                    chars,
                    baseLine,
                    index,
                    null
                )
                result.add(textLine)
                baseLine += lineHeight
                lineTop += lineHeight
            }
            baseLine += paragraphSpacing
            lineTop += paragraphSpacing
        }
    }
    return result
}

private fun textChars(
    isLastLine: Boolean,
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint
): List<TextChar> {
    val hasEmoji = words.containsEmoji()
//    sout("textChars hasEmoji:$hasEmoji")
    val chars =
        if (isLastLine || hasEmoji) {
            getCharsNormal(words, textPaint)
        } else {
            getChars(words, visibleWidth, textPaint)
        }
    return chars
}

/**
 * 两端对齐排版
 */
private fun getChars(
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint
): List<TextChar> {
    val result = mutableListOf<TextChar>()
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    val desiredWidth = widthsArray.sum()
    val residualWidth: Float = visibleWidth - desiredWidth
    val gap: Float = residualWidth / words.length
    var x: Float = 0f
    var x1: Float = 0f
    words.forEachIndexed { index, c ->
        x1 =
            if (index != words.lastIndex) (x + widthsArray[index] + gap) else (x + widthsArray[index])
        result.add(TextChar(c.toString(), x, x1))
        x = x1
    }

    return result
}

/**
 * 自然排版
 */
private fun getCharsNormal(
    words: String,
    textPaint: TextPaint
): List<TextChar> {
    val result = mutableListOf<TextChar>()
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    var x: Float = 0f
    var x1: Float = 0f
    words.forEachIndexed { index, c ->
        x1 = (x + widthsArray[index])
        x = x1
    }
    result.add(TextChar(words, 0f, x1))

    return result
}

fun String.containsEmoji(): Boolean {
    val r2 = Regex("[\\p{So}\\p{Sk}\\p{Sm}\\p{Sc}\\p{S}\\p{Cf}\\p{Cs}]")
    return r2.containsMatchIn(this)
}

//        val text =
//            "微笑\uD83E\uDD23" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23哈哈哈哈哈哈✨" +
//                    "\uD83E\uDD23\uD83E\uDD23\uD83E\uDD23✨星星\uD83E\uDD23✨"

val string =
    "豫章故郡，洪都新府。星分翼轸(zhěn)，地接衡庐。襟三江而带五湖，控蛮荆而引瓯（ōu）越。物华天宝，龙光射牛斗之墟；人杰地灵，徐孺下陈蕃(fān)之榻。雄州雾列，俊采星驰，台隍(huáng)枕夷夏之交，宾主尽东南之美。都督阎公之雅望，棨(qǐ )戟遥临；宇文新州之懿(yì)范，襜(chān )帷(wéi)暂驻。十旬休假，胜友如云；千里逢迎，高朋满座。腾蛟起凤，孟学士之词宗；紫电清霜，王将军之武库。家君作宰，路出名区；童子何知，躬逢胜饯。\n" +
            "　　时维九月，序属三秋。潦（lǎo）水尽而寒潭清，烟光凝而暮山紫。俨(yǎn)骖騑(cān fēi)于上路，访风景于崇阿(ē)。临帝子之长洲，得天人之旧馆。层峦耸翠，上出重霄；飞阁流（一作 翔）丹，下临无地。鹤汀（tīng）凫(fú )渚（zhǔ），穷岛屿之萦(yíng)回；桂殿兰宫，即（一作 列）冈峦之体势。\n" +
            "　　披绣闼（tà），俯雕甍(méng )。山原旷其盈视，川泽纡(yū)其骇瞩。闾(lǘ)阎(yán) 扑地，钟鸣鼎食之家；舸（gě)舰弥津，青雀黄龙之舳（zhú）。云销雨霁(jì)，彩彻区明（或作 虹销雨霁，彩彻云衢 qú）。落霞与孤鹜(wù)齐飞，秋水共长天一色。渔舟唱晚，响穷彭蠡（l ǐ）之滨；雁阵惊寒，声断衡阳之浦。\n" +
            "　　遥襟甫畅，逸兴遄(chuán)飞。爽籁发而清风生，纤歌凝而白云遏(è)。睢(suī)园绿竹，气凌彭泽之樽；邺(yè)水朱华，光照临川之笔。四美具，二难并。穷睇眄(dì miǎn)于中天，极娱游于暇日。天高地迥(jiǒng)，觉宇宙之无穷；兴尽悲来，识盈虚之有数。望长安于日下，目吴会（kuài）于云间。地势极而南溟(míng)深，天柱高而北辰远。关山难越，谁悲失路之人；萍水相逢，尽是他乡之客。怀帝阍(hūn)而不见，奉宣室以何年。\n" +
            "　　嗟(jiē)乎！时运不齐，命途多舛(chuǎn)；冯唐易老，李广难封。屈贾谊（yì）于长沙，非无圣主；窜梁鸿于海曲，岂乏明时？所赖君子见机，达人知命。老当益壮，宁移白首之心？穷且益坚，不坠青云之志。酌贪泉而觉爽，处涸辙（hé zhé）以犹欢。北海虽赊（shē），扶摇可接；东隅(yú)已逝，桑榆非晚。孟尝高洁，空余报国之情；阮籍猖狂，岂效穷途之哭！\n" +
            "　　勃，三尺微命，一介书生。无路请缨，等终军之弱冠（guàn）；有怀投笔，慕宗悫（què）之长风。舍簪（zān）笏（hù）于百龄，奉晨昏于万里。非谢家之宝树，接孟氏之芳邻。他日趋庭，叨(tāo)陪鲤对；今兹捧袂(mèi)，喜托龙门。杨意不逢，抚凌云而自惜；钟期既遇，奏流水以何惭？\n" +
            "　　呜呼！胜地不常，盛筵(yán)难再；兰亭已矣，梓(zǐ) 泽丘墟。临别赠言，幸承恩于伟饯；登高作赋，是所望于群公。敢竭鄙怀，恭疏短引；一言均赋，四韵俱成。请洒潘江，各倾陆海云尔。　\n" +
            "　　滕王高阁临江渚，佩玉鸣鸾罢歌舞。\n" +
            "　　画栋朝飞南浦云，珠帘暮卷西山雨。\n" +
            "　　闲云潭影日悠悠，物换星移几度秋。\n" +
            "　　阁中帝子今何在？槛外长江空自流。"