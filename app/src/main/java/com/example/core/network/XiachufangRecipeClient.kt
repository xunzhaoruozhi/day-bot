package com.example.core.network

import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.CalorieLookupCatalog
import com.example.data.RecipeCategory
import com.example.data.RecipeCategoryGroup
import com.example.data.RecipeDetail
import com.example.data.RecipeIngredient
import com.example.data.RecipeSearchCard
import com.example.data.RecipeStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real Xiachufang (下厨房) Recipe API Client ported directly from the user's recipe workflow:
 * - GET  /juno/api/v2/categories/tree.json
 * - POST /juno/api/v2/search/universal_search_v2.json (q, search_type=1091, size)
 * - GET  /juno/api/v2/recipes/show_v2.json?id=<id>&mode=full
 */
class XiachufangRecipeClient {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedCategories: List<RecipeCategoryGroup>? = null

    suspend fun fetchCategories(forceRefresh: Boolean = false): AppResult<List<RecipeCategoryGroup>> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                cachedCategories?.takeIf { it.isNotEmpty() }?.let {
                    return@withContext AppResult.Success(it)
                }
            }
            try {
                val request = baseRequestBuilder("$API_BASE/categories/tree.json")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext AppResult.Failure(DayOsError.Unexpected("获取下厨房分类失败 (HTTP ${resp.code})"))
                    }
                    val raw = resp.body?.string().orEmpty()
                    val groups = parseCategoriesJson(raw)
                    if (groups.isEmpty()) {
                        return@withContext AppResult.Failure(DayOsError.Unexpected("分类数据为空，请稍后重试"))
                    }
                    cachedCategories = groups
                    AppResult.Success(groups)
                }
            } catch (ex: Exception) {
                AppResult.Failure(DayOsError.Unexpected("加载下厨房分类失败：${ex.message ?: ex.javaClass.simpleName}"))
            }
        }

    suspend fun searchRecipes(keyword: String, size: Int = 24): AppResult<List<RecipeSearchCard>> =
        withContext(Dispatchers.IO) {
            val q = keyword.trim()
            if (q.isEmpty()) {
                return@withContext AppResult.Failure(DayOsError.Validation("请输入想搜索的菜名或食材"))
            }
            try {
                val formBody = FormBody.Builder()
                    .add("q", q)
                    .add("search_type", "1091")
                    .add("size", size.coerceIn(6, 40).toString())
                    .build()
                val request = baseRequestBuilder("$API_BASE/search/universal_search_v2.json")
                    .post(formBody)
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext AppResult.Failure(DayOsError.Unexpected("搜索下厨房菜谱失败 (HTTP ${resp.code})"))
                    }
                    val raw = resp.body?.string().orEmpty()
                    val cards = parseSearchResultsJson(raw)
                    AppResult.Success(cards)
                }
            } catch (ex: Exception) {
                AppResult.Failure(DayOsError.Unexpected("搜索菜谱网络异常：${ex.message ?: ex.javaClass.simpleName}"))
            }
        }

    suspend fun fetchRecipeDetail(recipeId: String): AppResult<RecipeDetail> =
        withContext(Dispatchers.IO) {
            val cleanId = recipeId.trim()
            if (cleanId.isEmpty()) {
                return@withContext AppResult.Failure(DayOsError.Validation("菜谱 ID 不能为空"))
            }
            try {
                val request = baseRequestBuilder("$API_BASE/recipes/show_v2.json?id=$cleanId&mode=full")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext AppResult.Failure(DayOsError.Unexpected("获取菜谱详情失败 (HTTP ${resp.code})"))
                    }
                    val raw = resp.body?.string().orEmpty()
                    val detail = parseRecipeDetailJson(raw, cleanId)
                        ?: return@withContext AppResult.Failure(DayOsError.NotFound("未找到菜谱 #$cleanId 或接口返回异常"))
                    AppResult.Success(detail)
                }
            } catch (ex: Exception) {
                AppResult.Failure(DayOsError.Unexpected("获取菜谱详情异常：${ex.message ?: ex.javaClass.simpleName}"))
            }
        }

    private fun baseRequestBuilder(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/json, text/plain, */*")
        .header("Referer", "$SITE_BASE/")

    companion object {
        const val SITE_BASE = "https://www.xiachufang.com"
        const val API_BASE = "$SITE_BASE/juno/api/v2"
        const val IMG_HOST = "https://i2.chuimg.com"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        fun parseCategoriesJson(rawJson: String): List<RecipeCategoryGroup> = runCatching {
            val root = JSONObject(rawJson)
            val content = root.optJSONArray("content") ?: return emptyList()
            buildList {
                for (i in 0 until content.length()) {
                    val g = content.optJSONObject(i) ?: continue
                    val gName = g.optString("name", "").trim()
                    if (gName.isEmpty()) continue
                    val catArr = g.optJSONArray("categories") ?: JSONArray()
                    val cats = buildList {
                        for (j in 0 until catArr.length()) {
                            val c = catArr.optJSONObject(j) ?: continue
                            val cName = c.optString("name", "").trim()
                            if (cName.isNotEmpty()) {
                                add(RecipeCategory(id = c.optString("id", "$i-$j"), name = cName))
                            }
                        }
                    }
                    if (cats.isNotEmpty()) {
                        add(RecipeCategoryGroup(id = g.optString("id", "$i"), name = gName, categories = cats))
                    }
                }
            }
        }.getOrDefault(emptyList())

        fun parseSearchResultsJson(rawJson: String): List<RecipeSearchCard> = runCatching {
            val root = JSONObject(rawJson)
            val body = root.optJSONObject("content") ?: return emptyList()
            val arr = body.optJSONArray("content") ?: return emptyList()
            val seen = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val holder = item.optJSONObject("content") ?: continue
                    if (holder.optBoolean("is_ad", false)) continue
                    val obj = holder.optJSONObject("object") ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty() || !seen.add(id)) continue

                    val ingredients = obj.optJSONArray("ingredient")
                    val photo280 = if (obj.isNull("photo280")) "" else obj.optString("photo280", "")
                    val photo = if (obj.isNull("photo")) "" else obj.optString("photo", "")
                    val cover = photo280.ifBlank { photo }
                    if ((ingredients == null || ingredients.length() == 0) && cover.isBlank()) continue

                    val author = obj.optJSONObject("author")?.optString("name", "").orEmpty()
                    val desc = if (obj.isNull("desc")) "" else obj.optString("desc", "").trim()
                    add(
                        RecipeSearchCard(
                            id = id,
                            name = name,
                            description = desc,
                            author = author.ifBlank { "下厨房厨友" },
                            coverUrl = cover,
                            ingredientCount = ingredients?.length() ?: 0
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun parseRecipeDetailJson(rawJson: String, fallbackId: String): RecipeDetail? = runCatching {
            val root = JSONObject(rawJson)
            if (root.optString("status", "") != "ok") return null
            val r = root.optJSONObject("content")?.optJSONObject("recipe") ?: return null
            val id = r.optString("id", fallbackId).ifBlank { fallbackId }
            val name = r.optString("name", "").trim()
            if (name.isEmpty()) return null

            val authorObj = r.optJSONObject("author")
            val authorName = authorObj?.optString("name", "").orEmpty().ifBlank { "下厨房厨友" }
            val authorLoc = authorObj?.optString("ip_location", "").orEmpty()

            val ingredients = buildList {
                val ingArr = r.optJSONArray("ingredient") ?: JSONArray()
                for (i in 0 until ingArr.length()) {
                    val ing = ingArr.optJSONObject(i) ?: continue
                    val ingName = ing.optString("name", "").trim()
                    if (ingName.isEmpty()) continue
                    add(
                        RecipeIngredient(
                            name = ingName,
                            amount = if (ing.isNull("amount")) "" else ing.optString("amount", "").trim(),
                            category = if (ing.isNull("cat")) "" else ing.optString("cat", "").trim()
                        )
                    )
                }
            }

            val steps = buildList {
                val instArr = r.optJSONArray("instruction") ?: JSONArray()
                for (i in 0 until instArr.length()) {
                    val st = instArr.optJSONObject(i) ?: continue
                    val text = if (st.isNull("text")) "" else st.optString("text", "").trim()
                    val url = if (st.isNull("url")) "" else st.optString("url", "").trim()
                    val photo800 = if (st.isNull("photo800")) "" else st.optString("photo800", "").trim()
                    val ident = if (st.isNull("ident")) "" else st.optString("ident", "").trim()
                    if (text.isEmpty() && ident.isEmpty() && url.isEmpty()) continue
                    val imgUrl = url.ifBlank {
                        if (ident.isNotBlank()) "$IMG_HOST/$ident?imageView2/2/w/600/interlace/1/q/75" else ""
                    }
                    add(
                        RecipeStep(
                            index = size + 1,
                            text = text,
                            imageUrl = imgUrl,
                            photo800Url = photo800.ifBlank { imgUrl }
                        )
                    )
                }
            }

            val photo640 = if (r.isNull("photo640")) "" else r.optString("photo640", "")
            val photo = if (r.isNull("photo")) "" else r.optString("photo", "")
            val coverIdent = if (r.isNull("ident")) "" else r.optString("ident", "")
            val coverUrl = photo640.ifBlank { photo }.ifBlank {
                if (coverIdent.isNotBlank()) "$IMG_HOST/$coverIdent?imageView2/2/w/640/interlace/1/q/75" else ""
            }
            val desc = (if (r.isNull("desc")) "" else r.optString("desc", ""))
                .ifBlank { if (r.isNull("summary")) "" else r.optString("summary", "") }
                .trim()
            val pageUrl = (if (r.isNull("url")) "" else r.optString("url", ""))
                .ifBlank { "$SITE_BASE/recipe/$id/" }

            RecipeDetail(
                id = id,
                name = name,
                description = desc,
                url = pageUrl,
                authorName = authorName,
                authorLocation = authorLoc,
                coverUrl = coverUrl,
                ingredients = ingredients,
                steps = steps,
                estimatedKcal = estimateRecipeKcal(name, ingredients)
            )
        }.getOrNull()

        /**
         * Estimates a realistic per-serving calorie count from recipe title + ingredients.
         */
        fun estimateRecipeKcal(name: String, ingredients: List<RecipeIngredient>): Int {
            var matchedSum = 0
            var matchedCount = 0
            val foodCatalog = CalorieLookupCatalog.items.filter { !it.isExercise }
            ingredients.forEach { ing ->
                val hit = foodCatalog.firstOrNull { item ->
                    ing.name.contains(item.name.take(2), ignoreCase = true) ||
                        item.name.contains(ing.name.take(2), ignoreCase = true)
                }
                if (hit != null) {
                    matchedSum += (hit.kcalPerUnit * 0.65f).toInt()
                    matchedCount++
                }
            }
            val titleBoost = when {
                name.contains("沙拉") || name.contains("凉拌") || name.contains("清炒") || name.contains("水煮") -> 240
                name.contains("减脂") || name.contains("低卡") || name.contains("鸡胸") || name.contains("汤") -> 310
                name.contains("红烧") || name.contains("糖醋") || name.contains("油炸") || name.contains("五花肉") -> 560
                name.contains("蛋糕") || name.contains("甜品") || name.contains("奶茶") -> 490
                else -> 400
            }
            if (matchedCount == 0) return titleBoost
            val blended = ((matchedSum.coerceIn(140, 820) * 0.6) + (titleBoost * 0.4)).toInt()
            return blended.coerceIn(150, 900)
        }

        fun serializeIngredients(list: List<RecipeIngredient>): String = JSONArray().apply {
            list.forEach { ing ->
                put(
                    JSONObject()
                        .put("name", ing.name)
                        .put("amount", ing.amount)
                        .put("category", ing.category)
                )
            }
        }.toString()

        fun deserializeIngredients(json: String): List<RecipeIngredient> = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RecipeIngredient(
                            name = o.optString("name", ""),
                            amount = o.optString("amount", ""),
                            category = o.optString("category", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun serializeSteps(list: List<RecipeStep>): String = JSONArray().apply {
            list.forEach { st ->
                put(
                    JSONObject()
                        .put("index", st.index)
                        .put("text", st.text)
                        .put("imageUrl", st.imageUrl)
                        .put("photo800Url", st.photo800Url)
                )
            }
        }.toString()

        fun deserializeSteps(json: String): List<RecipeStep> = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RecipeStep(
                            index = o.optInt("index", i + 1),
                            text = o.optString("text", ""),
                            imageUrl = o.optString("imageUrl", ""),
                            photo800Url = o.optString("photo800Url", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
