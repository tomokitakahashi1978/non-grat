package com.example.data.catalog

import java.text.Normalizer
import java.util.Locale

internal fun digi(
    code: String,
    name: String,
    maker: String,
    year: Int,
    month: Int,
    spec: String,
    prob: String,
    border: Double,
    yt: Int = 0,
    lt: Boolean = false,
    notes: String = ""
): CatalogMachineEntity = CatalogMachineEntity(
    code = code,
    name = name,
    maker = maker,
    releaseYear = year,
    releaseMonth = month,
    specType = spec,
    probabilityLabel = prob,
    equalBorder = border,
    hasYuTime = yt > 0,
    yuTimeCeiling = yt,
    hasLuckyTrigger = lt,
    notes = notes
)

/**
 * Normalizes Japanese and ASCII text for fast, forgiving catalog search:
 * - NFKC full-width -> half-width alphanumerics
 * - Hiragana -> Katakana
 * - Lowercase & strip spaces / punctuation separators
 */
fun normalizeJapaneseSearch(input: String): String {
    if (input.isBlank()) return ""
    val nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC).lowercase(Locale.JAPAN)
    val sb = StringBuilder(nfkc.length)
    for (ch in nfkc) {
        when {
            ch in '\u3041'..'\u3096' -> sb.append((ch.code + 0x60).toChar())
            ch.isWhitespace() || ch == '・' || ch == '〜' || ch == '～' || ch == '-' || ch == 'ー' -> Unit
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private val SERIES_READING_ALIASES: List<Pair<String, String>> = listOf(
    "海物語" to "ウミモノガタリウミ",
    "大海" to "オオウミウミ",
    "沖縄" to "オキナワウミ",
    "地中海" to "チチュウカイウミ",
    "新海" to "シンウミウミ",
    "北斗" to "ホクト",
    "無双" to "ムソウ",
    "暴凶星" to "ボウキョウセイ",
    "牙狼" to "ガロ",
    "慶次" to "ケイジハナノケイジ",
    "エヴァンゲリオン" to "エヴァエバ",
    "東京喰種" to "トウキョウグールグール",
    "東京リベンジャーズ" to "トウリベリベンジャーズ",
    "炎炎" to "エンエンショウボウタイ",
    "からくり" to "カラクリサーカス",
    "大工の源さん" to "ゲンサンイダテン",
    "韋駄天" to "イダテンゲンサン",
    "戦国乙女" to "センゴクオトメオトメ",
    "必殺" to "ヒッサツシゴトニンシオキニン",
    "仕事人" to "シゴトニン",
    "仕置人" to "シオキニン",
    "Re:ゼロ" to "リゼロゼロカラ",
    "魔法少女まどか" to "マドカマドマギ",
    "超電磁砲" to "レールガンチョウデンジホウ",
    "禁書目録" to "インデックスキンショ",
    "一方通行" to "アクセラレータ",
    "緋弾のアリア" to "アリアヒダン",
    "番長" to "バンチョウオス",
    "吉宗" to "ヨシムネ",
    "冬のソナタ" to "フユソナ",
    "宇宙戦艦ヤマト" to "ヤマト",
    "乃木坂" to "ノギザカ",
    "頭文字D" to "イニシャルDイニD",
    "一騎当千" to "イッキトウセン",
    "義風堂々" to "ギフウドウドウ",
    "黄門ちゃま" to "コウモンチャマ",
    "水戸黄門" to "ミトコウモン",
    "地獄少女" to "ジゴクショウジョ",
    "貞子" to "サダコリング",
    "蒼穹のファフナー" to "ファフナー",
    "戦姫絶唱シンフォギア" to "シンフォギア",
    "機動戦士ガンダム" to "ガンダム",
    "逆襲のシャア" to "シャア",
    "銀河鉄道999" to "ギンガテツドウ",
    "銀河英雄伝説" to "ギンエイデン",
    "百花繚乱" to "ヒャッカリョウラン",
    "盾の勇者" to "タテノユウシャ",
    "転生したらスライム" to "テンスラスライム",
    "ダンジョンに出会いを" to "ダンマチ",
    "異世界でチート" to "イセチート",
    "範馬刃牙" to "バキハンマバキ",
    "刃牙" to "バキ",
    "獣王" to "ジュウオウ",
    "聖戦士ダンバイン" to "ダンバイン",
    "甲鉄城のカバネリ" to "カバネリ",
    "交響詩篇エウレカ" to "エウレカ",
    "中森明菜" to "アキナナカモリアキナ",
    "野生の王国" to "ヤセイノオウコク",
    "乗物娘" to "ノリモノムスメ",
    "桃太郎電鉄" to "モモテツ",
    "女神のカフェテラス" to "カフェテラス",
    "虚構推理" to "キョコウスイリ",
    "華牌" to "ハナパイ",
    "春一番" to "ハルイチバン",
    "蒼天の拳" to "ソウテンノケン",
    "真・花の慶次" to "シンハナノケイジ"
)

fun CatalogMachineEntity.matchesSearchQuery(rawQuery: String): Boolean {
    val q = normalizeJapaneseSearch(rawQuery)
    if (q.isEmpty()) return true
    if (normalizeJapaneseSearch(name).contains(q)) return true
    if (normalizeJapaneseSearch(maker).contains(q)) return true
    if (normalizeJapaneseSearch(notes).contains(q)) return true
    if (normalizeJapaneseSearch(probabilityLabel).contains(q)) return true
    for ((key, reading) in SERIES_READING_ALIASES) {
        if (name.contains(key) && normalizeJapaneseSearch(reading).contains(q)) {
            return true
        }
    }
    return false
}
