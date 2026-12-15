package com.example.data

enum class MachineCategory(val label: String) {
    ALL("すべて"),
    YUTIME("遊タイム搭載"),
    LT_MIDDLE("LT・ミドル"),
    DEKAHESO("デカヘソ・特殊")
}

data class PresetMachine(
    val idKey: String,
    val name: String,
    val releaseMonth: String,
    val category: MachineCategory,
    val equalBorder: Double,
    val border28: Double,
    val hasYuTime: Boolean,
    val yuTimeCeiling: Int,
    val specSummary: String
)

object PresetMachinesCatalog {
    /**
     * Real pachinko machines released over the past 12 months (2025/12 - 2026/12)
     * plus active hall staples, with equal-exchange (25.0) and 28-ball (3.57 yen) borderlines.
     */
    val recentYearMachines: List<PresetMachine> = listOf(
        PresetMachine(
            idKey = "preset_202612_cafe_terrace",
            name = "e女神のカフェテラス ヒロイン's コレクション",
            releaseMonth = "2026年12月",
            category = MachineCategory.DEKAHESO,
            equalBorder = 31.8,
            border28 = 33.7,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "LT搭載ハイミドル • 2026/12導入"
        ),
        PresetMachine(
            idKey = "preset_202612_million_god",
            name = "eミリオンゴッド-天空の雷撃-",
            releaseMonth = "2026年12月",
            category = MachineCategory.DEKAHESO,
            equalBorder = 30.0,
            border28 = 31.8,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "LT搭載ミドル • 2026/12導入"
        ),
        PresetMachine(
            idKey = "preset_202612_garo13",
            name = "e牙狼13 ハガネを継ぐ者",
            releaseMonth = "2026年12月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.3,
            border28 = 17.3,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "LT搭載ハイミドル • 2026/12導入"
        ),
        PresetMachine(
            idKey = "preset_202611_momotetsu",
            name = "桃太郎電鉄 〜ぱちんこも定番！〜",
            releaseMonth = "2026年11月",
            category = MachineCategory.YUTIME,
            equalBorder = 20.2,
            border28 = 21.4,
            hasYuTime = true,
            yuTimeCeiling = 250,
            specSummary = "甘デジ 1/89.8 • 遊タイム250G • 2026/11導入"
        ),
        PresetMachine(
            idKey = "preset_202611_sao_alicization",
            name = "eソードアート・オンライン アリシゼーション 夜空",
            releaseMonth = "2026年11月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.8,
            border28 = 17.8,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチLT • 2026/11導入"
        ),
        PresetMachine(
            idKey = "preset_202610_wanwan77",
            name = "eACわんわんパラダイスCELEBRATION 77ver.",
            releaseMonth = "2026年10月",
            category = MachineCategory.YUTIME,
            equalBorder = 16.3,
            border28 = 17.3,
            hasYuTime = true,
            yuTimeCeiling = 149,
            specSummary = "甘デジ 1/77.7 • 遊タイム149G • 2026/10導入"
        ),
        PresetMachine(
            idKey = "preset_202609_takt_op",
            name = "eタクトオーパス デスティニー",
            releaseMonth = "2026年9月",
            category = MachineCategory.DEKAHESO,
            equalBorder = 41.4,
            border28 = 43.7,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチLT特殊高スタート • 2026/09導入"
        ),
        PresetMachine(
            idKey = "preset_202608_haruichiban",
            name = "P 春一番 2026",
            releaseMonth = "2026年8月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 18.9,
            border28 = 20.0,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "甘デジST • 2026/08導入"
        ),
        PresetMachine(
            idKey = "preset_202608_bancho99",
            name = "eぱちんこ押忍！番長 漢の頂 99ver.",
            releaseMonth = "2026年8月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.8,
            border28 = 17.8,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "甘デジスマパチ • 2026/08導入"
        ),
        PresetMachine(
            idKey = "preset_202607_shigotonin6",
            name = "eぱちんこ 必殺仕事人Ⅵ",
            releaseMonth = "2026年7月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.8,
            border28 = 17.8,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチミドル • 2026/07導入"
        ),
        PresetMachine(
            idKey = "preset_202606_keiji87",
            name = "PA花の慶次〜傾奇一転 87ver.",
            releaseMonth = "2026年6月",
            category = MachineCategory.YUTIME,
            equalBorder = 17.5,
            border28 = 18.6,
            hasYuTime = true,
            yuTimeCeiling = 260,
            specSummary = "甘デジ 1/87.8 • 遊タイム260G • 2026/06導入"
        ),
        PresetMachine(
            idKey = "preset_202604_lycoris",
            name = "eリコリス・リコイル",
            releaseMonth = "2026年4月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.6,
            border28 = 17.6,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチLT • 2026/04導入"
        ),
        PresetMachine(
            idKey = "preset_202604_komakoma89",
            name = "PAコマコマ倶楽部 with 坂本冬美 89ver.",
            releaseMonth = "2026年4月",
            category = MachineCategory.YUTIME,
            equalBorder = 18.2,
            border28 = 19.3,
            hasYuTime = true,
            yuTimeCeiling = 265,
            specSummary = "甘デジ 1/89.8 • 遊タイム265G • 2026/04導入"
        ),
        PresetMachine(
            idKey = "preset_202602_norimono77",
            name = "PA乗物娘 2nd season 77ver.",
            releaseMonth = "2026年2月",
            category = MachineCategory.YUTIME,
            equalBorder = 16.6,
            border28 = 17.6,
            hasYuTime = true,
            yuTimeCeiling = 159,
            specSummary = "甘デジ 1/77.1 • 遊タイム159G • 2026/02導入"
        ),
        PresetMachine(
            idKey = "preset_202602_norimono59",
            name = "PA乗物娘 2nd season 59ver.",
            releaseMonth = "2026年2月",
            category = MachineCategory.YUTIME,
            equalBorder = 17.7,
            border28 = 18.8,
            hasYuTime = true,
            yuTimeCeiling = 160,
            specSummary = "超甘デジ 1/59.9 • 遊タイム160G • 2026/02導入"
        ),
        PresetMachine(
            idKey = "preset_202601_hanapai49",
            name = "P【超甘LT】華牌RR 1/49×99de遊タイム",
            releaseMonth = "2026年1月",
            category = MachineCategory.YUTIME,
            equalBorder = 16.8,
            border28 = 17.8,
            hasYuTime = true,
            yuTimeCeiling = 99,
            specSummary = "超甘LT 1/49.9 • 遊タイム99G • 2026/01導入"
        ),
        PresetMachine(
            idKey = "preset_202512_hokuto11",
            name = "e北斗の拳11 暴凶星",
            releaseMonth = "2025年12月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 17.0,
            border28 = 18.0,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "ハイLT 1/399 • 2025/12導入"
        ),
        PresetMachine(
            idKey = "preset_202512_eva17",
            name = "e新世紀エヴァンゲリオン 〜はじまりの記憶〜",
            releaseMonth = "2025年12月",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 16.5,
            border28 = 17.5,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチミドル • 2025/12導入"
        ),
        PresetMachine(
            idKey = "preset_202512_yasei6",
            name = "PA野生の王国Ⅵ",
            releaseMonth = "2025年12月",
            category = MachineCategory.YUTIME,
            equalBorder = 17.4,
            border28 = 18.4,
            hasYuTime = true,
            yuTimeCeiling = 299,
            specSummary = "甘デジ 1/99.9 • 遊タイム299G • 2025/12導入"
        ),
        PresetMachine(
            idKey = "preset_202512_oumi5sp",
            name = "e大海物語5スペシャル",
            releaseMonth = "定番現役",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 17.4,
            border28 = 18.5,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチ海ミドル • 定番稼働"
        ),
        PresetMachine(
            idKey = "preset_202512_index3",
            name = "eとある魔術の禁書目録3",
            releaseMonth = "定番現役",
            category = MachineCategory.LT_MIDDLE,
            equalBorder = 18.5,
            border28 = 19.6,
            hasYuTime = false,
            yuTimeCeiling = 0,
            specSummary = "スマパチLT • 定番稼働"
        )
    )
}
