package com.example.data

data class CalorieCatalogItem(
    val id: String,
    val name: String,
    val category: String, // 主食 | 肉蛋奶 | 蔬果轻食 | 饮品零食 | 常见运动
    val isExercise: Boolean,
    val unitLabel: String,
    val kcalPerUnit: Int,
    val macroNote: String
)

/**
 * Built-in local Chinese food & exercise calorie reference catalog (works 100% offline).
 */
object CalorieLookupCatalog {
    val categories = listOf("全部", "主食", "肉蛋奶", "蔬果轻食", "饮品零食", "常见运动")

    val items: List<CalorieCatalogItem> = listOf(
        // 主食
        CalorieCatalogItem("f_rice", "白米饭", "主食", false, "1 碗 (150g)", 174, "碳水 39g · 蛋白 3.9g"),
        CalorieCatalogItem("f_brown_rice", "糙米饭", "主食", false, "1 碗 (150g)", 166, "低GI · 膳食纤维丰富"),
        CalorieCatalogItem("f_oats", "纯燕麦片", "主食", false, "50g 干重", 188, "碳水 33g · 蛋白 6.5g"),
        CalorieCatalogItem("f_whole_bread", "全麦吐司", "主食", false, "2 片 (70g)", 172, "膳食纤维 4.5g"),
        CalorieCatalogItem("f_corn", "水煮甜玉米", "主食", false, "1 根 (200g)", 172, "低脂高纤维主食"),
        CalorieCatalogItem("f_sweet_potato", "蒸红薯 / 紫薯", "主食", false, "150g", 132, "慢碳饱腹感强"),
        CalorieCatalogItem("f_noodle", "清汤挂面 / 荞麦面", "主食", false, "1 碗 (100g 干)", 340, "碳水 71g · 建议配蔬菜"),
        CalorieCatalogItem("f_bun", "手工馒头", "主食", false, "1 个 (100g)", 223, "碳水 47g · 蛋白 7g"),
        CalorieCatalogItem("f_dumpling", "猪肉白菜水饺", "主食", false, "10 个", 390, "碳水 45g · 脂肪 15g"),
        // 肉蛋奶
        CalorieCatalogItem("f_chicken", "水煮/香煎鸡胸肉", "肉蛋奶", false, "150g", 198, "高蛋白 36g · 脂肪 3g"),
        CalorieCatalogItem("f_beef", "卤牛肉 / 瘦牛排", "肉蛋奶", false, "120g", 215, "高蛋白 29g · 补铁"),
        CalorieCatalogItem("f_egg", "水煮鸡蛋", "肉蛋奶", false, "1 个 (55g)", 78, "蛋白 6.8g · 脂肪 5g"),
        CalorieCatalogItem("f_shrimp", "白灼大虾", "肉蛋奶", false, "150g", 138, "高蛋白 28g · 极低脂"),
        CalorieCatalogItem("f_salmon", "香煎三文鱼", "肉蛋奶", false, "120g", 248, "富含 Omega-3 · 蛋白 24g"),
        CalorieCatalogItem("f_fish", "清蒸鲈鱼", "肉蛋奶", false, "150g", 158, "高蛋白 28g · 清淡控脂"),
        CalorieCatalogItem("f_milk", "纯牛奶 / 脱脂奶", "肉蛋奶", false, "250 ml", 135, "钙 260mg · 蛋白 8g"),
        CalorieCatalogItem("f_yogurt", "无糖希腊酸奶", "肉蛋奶", false, "150g", 105, "高蛋白 12g · 益生菌"),
        CalorieCatalogItem("f_tofu", "嫩豆腐 / 北豆腐", "肉蛋奶", false, "150g", 122, "植物蛋白 12g"),
        // 蔬果轻食
        CalorieCatalogItem("f_salad", "鸡胸肉轻食沙拉", "蔬果轻食", false, "1 份 (320g)", 360, "均衡碳蛋脂 · 少放沙拉酱"),
        CalorieCatalogItem("f_broccoli", "白灼西兰花", "蔬果轻食", false, "200g", 68, "维C丰富 · 极低热量"),
        CalorieCatalogItem("f_tomato", "番茄炒蛋（少油）", "蔬果轻食", false, "1 盘 (220g)", 215, "蛋白 11g · 番茄红素"),
        CalorieCatalogItem("f_apple", "红富士苹果", "蔬果轻食", false, "1 个 (200g)", 104, "低GI水果 · 果胶丰富"),
        CalorieCatalogItem("f_banana", "香蕉", "蔬果轻食", false, "1 根 (120g)", 108, "运动前快速补钾补碳"),
        CalorieCatalogItem("f_blueberry", "新鲜蓝莓", "蔬果轻食", false, "100g", 57, "花青素抗氧化"),
        CalorieCatalogItem("f_avocado", "牛油果", "蔬果轻食", false, "半个 (80g)", 128, "优质不饱和脂肪酸"),
        // 饮品零食
        CalorieCatalogItem("f_americano", "冰美式咖啡（无糖）", "饮品零食", false, "1 杯 (350ml)", 12, "提神促代谢 · 几乎零卡"),
        CalorieCatalogItem("f_latte", "拿铁咖啡（无糖全脂）", "饮品零食", false, "1 杯 (350ml)", 165, "牛奶热量 · 可换燕麦/脱脂"),
        CalorieCatalogItem("f_milktea", "标准糖珍珠奶茶", "饮品零食", false, "1 杯 (500ml)", 460, "高糖高脂 · 建议三分糖去料"),
        CalorieCatalogItem("f_nuts", "每日原味混合坚果", "饮品零食", false, "1 小包 (25g)", 152, "优质脂肪 · 控量食用"),
        CalorieCatalogItem("f_fried_chicken", "炸鸡腿 / 汉堡套餐", "饮品零食", false, "1 份", 680, "高热量高油 · 建议计划微调"),
        // 常见运动
        CalorieCatalogItem("e_walk", "户外快走 (6 km/h)", "常见运动", true, "30 分钟", 165, "膝盖友好 · 有氧燃脂"),
        CalorieCatalogItem("e_run", "户外慢跑 (8.5 km/h)", "常见运动", true, "30 分钟", 310, "心肺提升 · 高效燃脂"),
        CalorieCatalogItem("e_bike", "户外骑行 / 动感单车", "常见运动", true, "30 分钟", 260, "低冲击下肢有氧"),
        CalorieCatalogItem("e_swim", "自由泳 / 蛙泳", "常见运动", true, "30 分钟", 295, "全身塑形 · 零关节冲击"),
        CalorieCatalogItem("e_strength", "力量抗阻训练", "常见运动", true, "40 分钟", 240, "增肌提代谢 · 核心强化"),
        CalorieCatalogItem("e_rope", "中速跳绳", "常见运动", true, "15 分钟", 195, "高效率燃脂 · 注意热身"),
        CalorieCatalogItem("e_yoga", "拉伸 / 普拉提 / 瑜伽", "常见运动", true, "30 分钟", 115, "缓解久坐僵硬 · 助眠恢复"),
        CalorieCatalogItem("e_badminton", "羽毛球 / 篮球", "常见运动", true, "45 分钟", 340, "高趣味间歇有氧")
    )

    fun search(query: String, category: String = "全部"): List<CalorieCatalogItem> {
        val q = query.trim()
        return items.filter { item ->
            val catOk = category == "全部" || item.category == category
            val queryOk = q.isEmpty() ||
                item.name.contains(q, ignoreCase = true) ||
                item.macroNote.contains(q, ignoreCase = true) ||
                item.category.contains(q, ignoreCase = true)
            catOk && queryOk
        }
    }
}
