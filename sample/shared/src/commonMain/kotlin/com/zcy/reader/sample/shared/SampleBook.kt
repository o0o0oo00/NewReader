package com.zcy.reader.sample.shared

import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContent
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ParagraphComment
import kotlinx.coroutines.delay

/** 示例评论数据（真实项目中由宿主的评论服务提供）。 */
data class SampleComment(
    val author: String,
    val text: String,
    val meta: String = "",
)

/**
 * 示例书：六篇公有领域古文，按章懒加载，并附带少量段评/句评演示可选批注能力。
 */
object SampleBook {

    const val id = "sample-classical-essays"

    val chapters: List<Chapter> = listOf(
        Chapter("taohuayuan", "桃花源记 · 陶渊明", 0),
        Chapter("yueyanglou", "岳阳楼记 · 范仲淹", 1),
        Chapter("zuiwengting", "醉翁亭记 · 欧阳修", 2),
        Chapter("loushiming", "陋室铭 · 刘禹锡", 3),
        Chapter("ailianshuo", "爱莲说 · 周敦颐", 4),
        Chapter("tengwangge", "滕王阁序 · 王勃", 5),
    )

    val loader: ChapterContentLoader = ChapterContentLoader { chapterId ->
        delay(180)
        load(chapterId)
    }

    private fun load(chapterId: String): ChapterContent {
        val body = contents[chapterId] ?: return ChapterContent(content = "")
        val comments = comments[chapterId].orEmpty()
        val sentences = commentedSentences[chapterId].orEmpty()
        return ChapterContent(content = body, paragraphComments = comments, commentedSentenceIndices = sentences)
    }

    private val comments: Map<String, List<ParagraphComment>> = mapOf(
        "taohuayuan" to listOf(
            ParagraphComment(paragraphIndex = 0, myCount = 3, totalCount = 18, authorCommented = true),
            ParagraphComment(paragraphIndex = 2, myCount = 0, totalCount = 9, authorCommented = false),
        ),
        "yueyanglou" to listOf(
            ParagraphComment(paragraphIndex = 2, myCount = 1, totalCount = 12, authorCommented = false),
            ParagraphComment(paragraphIndex = 3, myCount = 4, totalCount = 26, authorCommented = true),
        ),
        "zuiwengting" to listOf(
            ParagraphComment(paragraphIndex = 0, myCount = 2, totalCount = 21, authorCommented = true),
        ),
        "tengwangge" to listOf(
            ParagraphComment(paragraphIndex = 2, myCount = 5, totalCount = 37, authorCommented = true),
            ParagraphComment(paragraphIndex = 4, myCount = 1, totalCount = 14, authorCommented = false),
        ),
    )

    private val commentedSentences: Map<String, Set<Int>> = mapOf(
        "taohuayuan" to setOf(2, 4, 9),
        "yueyanglou" to setOf(6, 12, 13),
        "zuiwengting" to setOf(1, 8),
        "loushiming" to setOf(3),
        "ailianshuo" to setOf(2, 4),
        "tengwangge" to setOf(5, 8, 12),
    )

    private val contents: Map<String, String> = mapOf(
        "taohuayuan" to """
            晋太元中，武陵人捕鱼为业。缘溪行，忘路之远近。忽逢桃花林，夹岸数百步，中无杂树，芳草鲜美，落英缤纷。渔人甚异之，复前行，欲穷其林。
            林尽水源，便得一山，山有小口，仿佛若有光。便舍船，从口入。初极狭，才通人。复行数十步，豁然开朗。土地平旷，屋舍俨然，有良田、美池、桑竹之属。阡陌交通，鸡犬相闻。其中往来种作，男女衣着，悉如外人。黄发垂髫，并怡然自乐。
            见渔人，乃大惊，问所从来。具答之。便要还家，设酒杀鸡作食。村中闻有此人，咸来问讯。自云先世避秦时乱，率妻子邑人来此绝境，不复出焉，遂与外人间隔。问今是何世，乃不知有汉，无论魏晋。此人一一为具言所闻，皆叹惋。余人各复延至其家，皆出酒食。停数日，辞去。此中人语云：“不足为外人道也。”
            既出，得其船，便扶向路，处处志之。及郡下，诣太守，说如此。太守即遣人随其往，寻向所志，遂迷，不复得路。
            南阳刘子骥，高尚士也，闻之，欣然规往。未果，寻病终。后遂无问津者。
        """.trimIndent().replace("\n", "\n　　").let { "　　$it" },

        "yueyanglou" to """
            庆历四年春，滕子京谪守巴陵郡。越明年，政通人和，百废具兴，乃重修岳阳楼，增其旧制，刻唐贤今人诗赋于其上，属予作文以记之。
            予观夫巴陵胜状，在洞庭一湖。衔远山，吞长江，浩浩汤汤，横无际涯，朝晖夕阴，气象万千，此则岳阳楼之大观也，前人之述备矣。然则北通巫峡，南极潇湘，迁客骚人，多会于此，览物之情，得无异乎？
            若夫淫雨霏霏，连月不开，阴风怒号，浊浪排空，日星隐曜，山岳潜形，商旅不行，樯倾楫摧，薄暮冥冥，虎啸猿啼。登斯楼也，则有去国怀乡，忧谗畏讥，满目萧然，感极而悲者矣。
            至若春和景明，波澜不惊，上下天光，一碧万顷，沙鸥翔集，锦鳞游泳，岸芷汀兰，郁郁青青。而或长烟一空，皓月千里，浮光跃金，静影沉璧，渔歌互答，此乐何极！登斯楼也，则有心旷神怡，宠辱偕忘，把酒临风，其喜洋洋者矣。
            嗟夫！予尝求古仁人之心，或异二者之为，何哉？不以物喜，不以己悲，居庙堂之高则忧其民，处江湖之远则忧其君。是进亦忧，退亦忧。然则何时而乐耶？其必曰“先天下之忧而忧，后天下之乐而乐”乎！噫！微斯人，吾谁与归？时六年九月十五日。
        """.trimIndent().replace("\n", "\n　　").let { "　　$it" },

        "zuiwengting" to """
            环滁皆山也。其西南诸峰，林壑尤美，望之蔚然而深秀者，琅琊也。山行六七里，渐闻水声潺潺，而泻出于两峰之间者，酿泉也。峰回路转，有亭翼然临于泉上者，醉翁亭也。作亭者谁？山之僧智仙也。名之者谁？太守自谓也。太守与客来饮于此，饮少辄醉，而年又最高，故自号曰醉翁也。醉翁之意不在酒，在乎山水之间也。山水之乐，得之心而寓之酒也。
            若夫日出而林霏开，云归而岩穴暝，晦明变化者，山间之朝暮也。野芳发而幽香，佳木秀而繁阴，风霜高洁，水落而石出者，山间之四时也。朝而往，暮而归，四时之景不同，而乐亦无穷也。
            至于负者歌于途，行者休于树，前者呼，后者应，伛偻提携，往来而不绝者，滁人游也。临溪而渔，溪深而鱼肥，酿泉为酒，泉香而酒洌，山肴野蔌，杂然而前陈者，太守宴也。宴酣之乐，非丝非竹，射者中，弈者胜，觥筹交错，起坐而喧哗者，众宾欢也。苍颜白发，颓然乎其间者，太守醉也。
            已而夕阳在山，人影散乱，太守归而宾客从也。树林阴翳，鸣声上下，游人去而禽鸟乐也。然而禽鸟知山林之乐，而不知人之乐；人知从太守游而乐，而不知太守之乐其乐也。醉能同其乐，醒能述以文者，太守也。太守谓谁？庐陵欧阳修也。
        """.trimIndent().replace("\n", "\n　　").let { "　　$it" },

        "loushiming" to "　　山不在高，有仙则名。水不在深，有龙则灵。斯是陋室，惟吾德馨。苔痕上阶绿，草色入帘青。谈笑有鸿儒，往来无白丁。可以调素琴，阅金经。无丝竹之乱耳，无案牍之劳形。南阳诸葛庐，西蜀子云亭。孔子云：何陋之有？",

        "ailianshuo" to """
            水陆草木之花，可爱者甚蕃。晋陶渊明独爱菊。自李唐来，世人甚爱牡丹。予独爱莲之出淤泥而不染，濯清涟而不妖，中通外直，不蔓不枝，香远益清，亭亭净植，可远观而不可亵玩焉。
            予谓菊，花之隐逸者也；牡丹，花之富贵者也；莲，花之君子者也。噫！菊之爱，陶后鲜有闻。莲之爱，同予者何人？牡丹之爱，宜乎众矣。
        """.trimIndent().replace("\n", "\n　　").let { "　　$it" },

        "tengwangge" to """
            豫章故郡，洪都新府。星分翼轸，地接衡庐。襟三江而带五湖，控蛮荆而引瓯越。物华天宝，龙光射牛斗之墟；人杰地灵，徐孺下陈蕃之榻。雄州雾列，俊采星驰。台隍枕夷夏之交，宾主尽东南之美。都督阎公之雅望，棨戟遥临；宇文新州之懿范，襜帷暂驻。十旬休假，胜友如云；千里逢迎，高朋满座。腾蛟起凤，孟学士之词宗；紫电青霜，王将军之武库。家君作宰，路出名区；童子何知，躬逢胜饯。
            时维九月，序属三秋。潦水尽而寒潭清，烟光凝而暮山紫。俨骖騑于上路，访风景于崇阿；临帝子之长洲，得天人之旧馆。层峦耸翠，上出重霄；飞阁流丹，下临无地。鹤汀凫渚，穷岛屿之萦回；桂殿兰宫，即冈峦之体势。
            披绣闼，俯雕甍，山原旷其盈视，川泽纡其骇瞩。闾阎扑地，钟鸣鼎食之家；舸舰弥津，青雀黄龙之舳。云销雨霁，彩彻区明。落霞与孤鹜齐飞，秋水共长天一色。渔舟唱晚，响穷彭蠡之滨；雁阵惊寒，声断衡阳之浦。
            遥襟甫畅，逸兴遄飞。爽籁发而清风生，纤歌凝而白云遏。睢园绿竹，气凌彭泽之樽；邺水朱华，光照临川之笔。四美具，二难并。穷睇眄于中天，极娱游于暇日。天高地迥，觉宇宙之无穷；兴尽悲来，识盈虚之有数。望长安于日下，目吴会于云间。地势极而南溟深，天柱高而北辰远。关山难越，谁悲失路之人？萍水相逢，尽是他乡之客。怀帝阍而不见，奉宣室以何年？
            嗟乎！时运不齐，命途多舛。冯唐易老，李广难封。屈贾谊于长沙，非无圣主；窜梁鸿于海曲，岂乏明时？所赖君子见机，达人知命。老当益壮，宁移白首之心？穷且益坚，不坠青云之志。酌贪泉而觉爽，处涸辙以犹欢。北海虽赊，扶摇可接；东隅已逝，桑榆非晚。孟尝高洁，空余报国之情；阮籍猖狂，岂效穷途之哭！
            勃，三尺微命，一介书生。无路请缨，等终军之弱冠；有怀投笔，慕宗悫之长风。舍簪笏于百龄，奉晨昏于万里。非谢家之宝树，接孟氏之芳邻。他日趋庭，叨陪鲤对；今兹捧袂，喜托龙门。杨意不逢，抚凌云而自惜；钟期既遇，奏流水以何惭？
            呜呼！胜地不常，盛筵难再；兰亭已矣，梓泽丘墟。临别赠言，幸承恩于伟饯；登高作赋，是所望于群公。敢竭鄙怀，恭疏短引；一言均赋，四韵俱成。请洒潘江，各倾陆海云尔：
            滕王高阁临江渚，佩玉鸣鸾罢歌舞。
            画栋朝飞南浦云，珠帘暮卷西山雨。
            闲云潭影日悠悠，物换星移几度秋。
            阁中帝子今何在？槛外长江空自流。
        """.trimIndent().replace("\n", "\n　　").let { "　　$it" },
    )

    private val paragraphThreads: Map<String, Map<Int, List<SampleComment>>> = mapOf(
        "taohuayuan" to mapOf(
            0 to listOf(
                SampleComment("书友_清风", "开篇就把人一下带进桃花源里了，画面感很强。", "2 小时前"),
                SampleComment("书友_南山", "“缘溪行，忘路之远近”，这七个字太有味道。", "1 小时前"),
                SampleComment("书友_青衫", "很喜欢这种不急不缓的叙述节奏。", "昨天"),
            ),
            2 to listOf(
                SampleComment("书友_听雨", "“不足为外人道也”留白极妙，读到这里心里一紧。", "3 小时前"),
                SampleComment("书友_归舟", "越读越觉得桃源不只是地方，也是一种心境。", "昨天"),
            ),
        ),
        "yueyanglou" to mapOf(
            2 to listOf(
                SampleComment("书友_明月", "阴雨天的洞庭湖写得让人发冷，气氛拉满。", "5 小时前"),
                SampleComment("书友_临川", "“满目萧然，感极而悲者矣”，迁客骚人的心境全在这一句。", "4 小时前"),
            ),
            3 to listOf(
                SampleComment("书友_清风", "晴天这一段一下亮起来了，和上一段对比真鲜明。", "2 小时前"),
                SampleComment("书友_南山", "“浮光跃金，静影沉璧”，写得太美了。", "1 小时前"),
                SampleComment("书友_听雨", "一阴一晴，两种心境，范公笔力惊人。", "昨天"),
            ),
        ),
        "zuiwengting" to mapOf(
            0 to listOf(
                SampleComment("书友_归舟", "“环滁皆山也”开门见山，干净利落。", "6 小时前"),
                SampleComment("书友_青衫", "跟着文字一路走到醉翁亭，移步换景很舒服。", "5 小时前"),
                SampleComment("书友_明月", "“醉翁之意不在酒”原来出自这里。", "昨天"),
            ),
        ),
        "tengwangge" to mapOf(
            2 to listOf(
                SampleComment("书友_临川", "“落霞与孤鹜齐飞，秋水共长天一色”，千古名句不必多说。", "10 分钟前"),
                SampleComment("书友_清风", "色彩和动静都写活了，隔着千年还能看见那片江天。", "8 分钟前"),
                SampleComment("书友_听雨", "这段值得抄下来反复读。", "昨天"),
            ),
            4 to listOf(
                SampleComment("书友_南山", "“老当益壮，宁移白首之心”，读来血气上涌。", "2 小时前"),
                SampleComment("书友_归舟", "王勃写这篇时还很年轻，却把失意和志气都写透了。", "1 小时前"),
            ),
        ),
    )

    private val sentenceThreadPool: List<List<SampleComment>> = listOf(
        listOf(
            SampleComment("书友_听雨", "这句是全文名句，忍不住画了波浪线。", "3 小时前"),
            SampleComment("书友_归舟", "每次读到这里都很有感触。", "昨天"),
        ),
        listOf(
            SampleComment("书友_临川", "节奏和用字都值得反复品。", "4 小时前"),
            SampleComment("书友_青衫", "摘抄本上又多了一句。", "昨天"),
        ),
        listOf(
            SampleComment("书友_明月", "短短一句就把气氛点出来了。", "5 小时前"),
            SampleComment("书友_清风", "同意楼上，读起来特别顺。", "3 小时前"),
        ),
    )

    private val sentenceThreads: Map<String, Map<Int, List<SampleComment>>> = mapOf(
        "taohuayuan" to mapOf(
            4 to listOf(
                SampleComment("书友_南山", "“不足为外人道也”，读到这里忽然有点怅然。", "3 小时前"),
                SampleComment("书友_听雨", "留白比写满更有余味。", "1 小时前"),
            ),
        ),
        "tengwangge" to mapOf(
            8 to listOf(
                SampleComment("书友_临川", "这句气势太足了，必须评论一下。", "20 分钟前"),
                SampleComment("书友_归舟", "背下来之后每次登高都会想起。", "昨天"),
            ),
        ),
    )

    fun paragraphThread(chapterId: String, paragraphIndex: Int): List<SampleComment> =
        paragraphThreads[chapterId]?.get(paragraphIndex)
            ?: listOf(
                SampleComment("书友_清风", "这一段写得很耐读，忍不住多看了几遍。", "2 小时前"),
                SampleComment("书友_南山", "画面感一下就出来了，古人落笔真讲究。", "1 小时前"),
            )

    fun sentenceThread(chapterId: String, sentenceIndex: Int): List<SampleComment> =
        sentenceThreads[chapterId]?.get(sentenceIndex)
            ?: sentenceThreadPool[(sentenceIndex.coerceAtLeast(0)) % sentenceThreadPool.size]

    /** 按引擎相同的规则（。！？… 断句，全章连续计数）取出句评对应的原句文本。 */
    fun sentenceText(chapterId: String, sentenceIndex: Int): String {
        val body = contents[chapterId] ?: return ""
        val paragraphs = body.split('\n').map { line ->
            line.trim { ch -> ch.code <= 0x20 || ch == '\u3000' }
        }
        var counter = 0
        val buffer = StringBuilder()
        for (paragraph in paragraphs) {
            if (paragraph.isEmpty()) continue
            for (ch in paragraph) {
                if (counter == sentenceIndex) buffer.append(ch)
                if (ch == '。' || ch == '！' || ch == '？' || ch == '…') counter++
            }
        }
        return buffer.toString().trim()
    }

}
