import http.server
import urllib.parse

BOOKS = {
    "1": ("斗破苍穹（mock）", "天蚕土豆", "这里是简介一：少年萧炎的故事。", "玄幻", [
        ("第一章 陨落的天才", [
            "“斗之力，三段！”望着测验魔石碑上面闪亮得甚至有些刺眼的五个大字，少年面无表情，唇角有着一抹自嘲。",
            "萧炎，萧家历史上空前绝后的斗气修炼天才。四岁练气，十岁拥有九段斗之气，十一岁突破十段斗之气，成功凝聚斗之气旋，一跃成为家族百年之内最年轻的斗者。",
            "然而，天才的头衔，却是在三年之前，戛然而止。三年之中，他的斗之气不进反退，直至如今的斗之力三段。",
            "“萧炎，斗之力，三段！级别：低级！”测验魔石碑旁，一位中年男子念出结果，目光中带着几分惋惜。",
            "人群之中，一道幸灾乐祸的嘲笑声忽然响了起来：“哟，这不是我们萧家的大天才吗？怎么今年还是三段啊？”",
            "萧炎抬了抬眼，望着那说话之人，三年前，这人可是跟在他身后唯唯诺诺的跟班，如今却是比起他这“天才”还要高上一段的斗者。",
            "“三十年河东，三十年河西，莫欺少年穷！”少年在心中轻声念着，攥紧了拳头。",
        ]),
        ("第二章 斗气大陆", [
            "得玛大陆，这是一个属于斗气的世界，没有花俏艳丽的魔法，有的，仅仅是繁衍到巅峰的斗气！",
            "在斗气大陆之上，斗气修炼的等级划分十分严谨：斗之气，斗者，斗师，大斗师，斗灵，斗王，斗皇，斗宗，斗尊，斗圣，以及那传说之中的斗帝。",
            "每一阶又分为一至九星，当修炼至九星巅峰，便可尝试突破，迈向更高的层次。",
            "萧炎回到自己的小院，盘腿坐到床上，闭目凝神，缓缓运转起体内的斗之气，试图冲破那困扰了他三年的瓶颈。",
            "然而，丹田之中的斗之气依旧如同死水一般，任凭他如何催动，也难以凝聚成旋。",
            "“难道我萧炎，真的要止步于此了吗？”少年睁开双眼，望着窗外渐渐暗下来的天色，低声自语。",
        ]),
        ("第三章 客人", [
            "清晨，萧家大厅之中，气氛有些凝重。",
            "一位身着华贵锦袍的老者端坐在客位之上，身后站着一名容貌娇美的少女，少女的目光扫过厅中众人，最终停在了角落里那道略显单薄的身影上。",
            "“纳兰嫣然？”萧炎微微一怔，随即想起了三年前那个跟在自己身后、笑得甜甜的小女孩。",
            "“萧叔叔，今日前来，是为了一件与萧炎有关的事。”老者缓缓开口，声音不大，却让整个大厅都安静了下来。",
            "萧炎抬起头，迎上少女的目光，那目光之中，早已没有了三年前的亲近，只剩下淡淡的疏离与……决绝。",
            "大厅之外，晨风拂过院中的老树，几片枯叶打着旋儿，落在了青石台阶上。",
        ]),
    ]),
    "2": ("凡人修仙传（mock）", "忘语", "简介二：一个普通山村小子，偶然下进入到当地江湖小门派，成了一名记名弟子。", "仙侠", [
        ("第一章 山边小村", [
            "二愣子睁大着双眼，直直望着茅草和烂泥糊成的黑屋顶，身上盖着的旧棉被，已呈灰黑色。",
            "二愣子出生在山边小村，村子不大，只有百来户人家，日出而作，日落而息。",
            "在他十岁那年，村里来了一个收徒的仙人，据说能教人长生不老之术。",
            "二愣子挤在人群里，仰着脑袋，看着那仙人衣袂飘飘的模样，心里第一次生出了某种说不清道不明的向往。",
            "山风从远处的林子里吹过来，带着松针和泥土的味道，吹动了他额前乱糟糟的头发。",
        ]),
        ("第二章 青牛镇", [
            "青牛镇是附近百里之内最大的镇子，逢五赶集，人来人往，颇为热闹。",
            "二愣子跟着三叔，挑着两担柴火，在人群里慢慢挪动。",
            "镇上张贴着一张告示，说是七玄门要招收记名弟子，年满十二的少年皆可前往一试。",
            "三叔眯着眼睛看了半天，回头拍了拍二愣子的肩膀：“去试试吧，总比一辈子砍柴强。”",
            "二愣子似懂非懂地点了点头，眼睛却一直盯着告示上那两个字——七玄。",
        ]),
    ]),
}

SEARCH_HTML = """<html><head><meta charset="utf-8"></head><body>
<div class="result-list">
  <div class="result-item"><h3><a href="/book/1/">斗破苍穹（mock）</a></h3><span class="author">天蚕土豆</span><span class="kind">玄幻</span><p class="intro">少年萧炎的逆袭之路，简介一。</p></div>
  <div class="result-item"><h3><a href="/book/2/">凡人修仙传（mock）</a></h3><span class="author">忘语</span><span class="kind">仙侠</span><p class="intro">一个普通山村小子的修仙故事，简介二。</p></div>
</div>
</body></html>"""


def toc_html(book_id):
    title, author, intro, kind, chapters = BOOKS[book_id]
    items = "".join(
        f'<dd><a href="/book/{book_id}/{i + 1}.html">{c[0]}</a></dd>'
        for i, c in enumerate(chapters)
    )
    return (
        f'<html><head><meta charset="utf-8"><title>{title}</title></head><body>'
        f'<h1>{title}</h1><div id="list"><dl>{items}</dl></div></body></html>'
    )


def content_html(book_id, chapter_index):
    title, _, _, _, chapters = BOOKS[book_id]
    if chapter_index < 1 or chapter_index > len(chapters):
        return None
    ctitle, paras = chapters[chapter_index - 1]
    body = "".join(f"&nbsp;&nbsp;&nbsp;&nbsp;{p}<br><br>" for p in paras)
    return (
        f'<html><head><meta charset="utf-8"><title>{ctitle}</title></head><body>'
        f'<h1>{ctitle}</h1><div id="content">{body}</div></body></html>'
    )


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print("REQ", self.path, flush=True)

    def _send(self, body, code=200):
        data = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        if path == "/search":
            q = urllib.parse.parse_qs(parsed.query)
            print("SEARCH", q.get("key"), flush=True)
            self._send(SEARCH_HTML)
            return
        parts = [p for p in path.split("/") if p]
        if len(parts) == 2 and parts[0] == "book" and parts[1] in BOOKS:
            self._send(toc_html(parts[1]))
            return
        if len(parts) == 3 and parts[0] == "book" and parts[1] in BOOKS and parts[2].endswith(".html"):
            html = content_html(parts[1], int(parts[2][:-5]))
            if html is not None:
                self._send(html)
                return
        self._send("not found", 404)


if __name__ == "__main__":
    server = http.server.ThreadingHTTPServer(("0.0.0.0", 8765), Handler)
    print("mock server on 8765", flush=True)
    server.serve_forever()
