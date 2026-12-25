package com.example.data

object MaterialsCatalog {
    val builtIn: List<MaterialSpec> = listOf(
        // Металлы
        MaterialSpec("steel_45", "Сталь 45", MaterialCategory.METAL, 7850f, 530f, 0.28f, 48f, 6.2e6f, 1510f, 0.88f, 0.34f, "#8D99AE"),
        MaterialSpec("stainless_316", "Нерж. сталь 316L", MaterialCategory.METAL, 8000f, 580f, 0.26f, 16f, 1.35e6f, 1400f, 0.92f, 0.22f, "#B4C2CF"),
        MaterialSpec("aluminum_6061", "Алюминий 6061", MaterialCategory.METAL, 2700f, 276f, 0.33f, 167f, 2.5e7f, 650f, 0.84f, 0.26f, "#CFD8DC"),
        MaterialSpec("titanium_ti64", "Титан Ti-6Al-4V", MaterialCategory.METAL, 4430f, 880f, 0.34f, 6.7f, 5.8e5f, 1660f, 0.86f, 0.30f, "#7F93A4"),
        MaterialSpec("copper_cu", "Медь Cu-ETP", MaterialCategory.METAL, 8960f, 210f, 0.34f, 398f, 5.8e7f, 1085f, 0.95f, 0.20f, "#E07A4B"),
        MaterialSpec("tungsten", "Вольфрам W", MaterialCategory.METAL, 19250f, 1100f, 0.18f, 173f, 1.8e7f, 3422f, 0.90f, 0.38f, "#5C6672"),
        MaterialSpec("bronze", "Бронза БрОФ", MaterialCategory.METAL, 8800f, 390f, 0.32f, 75f, 1.0e7f, 1010f, 0.91f, 0.27f, "#C58F4B"),
        MaterialSpec("cast_iron", "Чугун СЧ-25", MaterialCategory.METAL, 7200f, 250f, 0.16f, 55f, 1.1e6f, 1200f, 0.65f, 0.64f, "#525860"),

        // Композиты
        MaterialSpec("carbon_fiber", "Углепластик CF-T800", MaterialCategory.COMPOSITE, 1600f, 1450f, 0.42f, 11f, 6.5e4f, 340f, 0.32f, 0.28f, "#26323D"),
        MaterialSpec("kevlar", "Кевлар-49", MaterialCategory.COMPOSITE, 1440f, 2900f, 0.55f, 0.04f, 1e-10f, 450f, 0.05f, 0.72f, "#D9C26F"),
        MaterialSpec("fiberglass", "Стеклопластик G10", MaterialCategory.COMPOSITE, 1850f, 310f, 0.36f, 0.3f, 1e-11f, 280f, 0.08f, 0.50f, "#6E9987"),
        MaterialSpec("ti_carbide_comp", "Титан-карбид MMC", MaterialCategory.COMPOSITE, 4950f, 1720f, 0.25f, 24f, 9.2e5f, 2350f, 0.74f, 0.32f, "#4A5A6A"),

        // Керамика и стекло
        MaterialSpec("sic_ceramic", "Карбид кремния SiC", MaterialCategory.CERAMIC, 3210f, 2400f, 0.12f, 120f, 1e-3f, 2730f, 0.15f, 0.24f, "#3C4650"),
        MaterialSpec("corundum", "Корунд Al₂O₃", MaterialCategory.CERAMIC, 3950f, 2100f, 0.10f, 35f, 1e-12f, 2072f, 0.12f, 0.18f, "#EAEFF2"),
        MaterialSpec("armor_glass", "Бронестекло", MaterialCategory.CERAMIC, 2520f, 185f, 0.22f, 1.05f, 1e-12f, 1450f, 0.20f, 0.06f, "#68C8E8"),
        MaterialSpec("quartz_fused", "Плавленый кварц", MaterialCategory.CERAMIC, 2200f, 110f, 0.17f, 1.38f, 1e-14f, 1715f, 0.10f, 0.08f, "#A6E1FA"),

        // Полимеры и резина
        MaterialSpec("abs_plastic", "ABS-пластик", MaterialCategory.POLYMER, 1050f, 46f, 0.60f, 0.22f, 1e-13f, 215f, 0.04f, 0.44f, "#4C8BF5"),
        MaterialSpec("nylon_pa", "Нейлон PA66", MaterialCategory.POLYMER, 1140f, 82f, 0.56f, 0.25f, 1e-12f, 260f, 0.05f, 0.52f, "#CBD5DE"),
        MaterialSpec("neoprene", "Неопрен (резина)", MaterialCategory.POLYMER, 1230f, 24f, 0.92f, 0.19f, 1e-11f, 200f, 0.02f, 0.85f, "#23292F"),
        MaterialSpec("silicone_ht", "Термо-силикон", MaterialCategory.POLYMER, 1300f, 16f, 0.89f, 0.35f, 1e-13f, 320f, 0.03f, 0.74f, "#D96652"),

        // Экспериментальные вымышленные материалы
        MaterialSpec("vibranium_x", "Вибраниум-X", MaterialCategory.EXPERIMENTAL, 3650f, 6800f, 0.95f, 190f, 1.4e7f, 4800f, 0.96f, 0.14f, "#5C6BC0"),
        MaterialSpec("graphene_aero", "Графен-Аэрогель", MaterialCategory.EXPERIMENTAL, 180f, 3200f, 0.68f, 420f, 9.5e7f, 3900f, 0.45f, 0.40f, "#1E2D36"),
        MaterialSpec("plasma_quartz", "Плазма-Кварц", MaterialCategory.EXPERIMENTAL, 2900f, 2850f, 0.30f, 680f, 3.2e8f, 6500f, 0.60f, 0.08f, "#00E5FF"),
        MaterialSpec("antigrav_alloy", "Антиграв-Сплав", MaterialCategory.EXPERIMENTAL, 420f, 4100f, 0.78f, 260f, 5.5e7f, 5200f, 0.92f, 0.12f, "#00E676"),
        MaterialSpec("neutronium_0", "Нейтроний-0", MaterialCategory.EXPERIMENTAL, 42000f, 18500f, 0.08f, 1450f, 4.1e8f, 12000f, 0.98f, 0.16f, "#FF9100"),
    )

    fun resolve(id: String, custom: List<MaterialSpec> = emptyList()): MaterialSpec {
        return custom.firstOrNull { it.id == id }
            ?: builtIn.firstOrNull { it.id == id }
            ?: builtIn.first()
    }

    fun all(custom: List<MaterialSpec> = emptyList()): List<MaterialSpec> = custom + builtIn
}
