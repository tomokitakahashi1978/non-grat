package com.example.data.catalog

/**
 * Comprehensive pre-populated border dataset for Japanese Digipachi (デジパチ)
 * spanning 2019–2026 across all major makers (SANKYO, ビスティ, 三洋物産, サミー,
 * 京楽, 平和, 藤商事, ニューギン, サンセイR&D, 大一商会, 大都技研, 豊丸, メーシー,
 * コナミ, 高尾, 西陣, 竹屋, マルホン).
 *
 * Equal-exchange borders (等価ボーダー / 25玉・4円交換, 250 balls per 1,000 yen,
 * standard payout conditions) serve as baseline reference values.
 */
object CatalogSeedData {
    val machines: List<CatalogMachineEntity> by lazy {
        CatalogSeed2025_2026.machines +
            CatalogSeed2024.machines +
            CatalogSeed2023.machines +
            CatalogSeed2022_Classic.machines +
            CatalogSeedExtraDigipachi.machines
    }
}
