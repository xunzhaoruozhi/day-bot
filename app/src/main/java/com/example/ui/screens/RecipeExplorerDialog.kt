package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.result.AppResult
import com.example.data.RecipeCategoryGroup
import com.example.data.RecipeDetail
import com.example.data.RecipeSearchCard
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun XiachufangRecipeExplorerDialog(
    savedRecipes: List<RecipeDetail>,
    viewModel: DayOsViewModel,
    initialKeyword: String = "",
    onLogRecipeToDiet: (RecipeDetail) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) } // 0: 搜索, 1: 分类树, 2: 我的收藏
    var searchQuery by remember { mutableStateOf(initialKeyword.ifBlank { "减脂鸡胸肉" }) }
    var searchResults by remember { mutableStateOf<List<RecipeSearchCard>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var categoryGroups by remember { mutableStateOf<List<RecipeCategoryGroup>>(emptyList()) }
    var selectedGroupIndex by remember { mutableIntStateOf(0) }
    var isLoadingCategories by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf<String?>(null) }

    var activeDetail by remember { mutableStateOf<RecipeDetail?>(null) }
    var isLoadingDetail by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }

    val savedIds = remember(savedRecipes) { savedRecipes.map { it.id }.toSet() }

    fun runSearch(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        searchQuery = q
        activeTab = 0
        scope.launch {
            isSearching = true
            searchError = null
            when (val res = viewModel.searchXiachufangRecipes(q)) {
                is AppResult.Success -> searchResults = res.data
                is AppResult.Failure -> searchError = res.error.userMessage
            }
            isSearching = false
        }
    }

    fun openRecipeDetail(recipeId: String) {
        val savedLocal = savedRecipes.firstOrNull { it.id == recipeId }
        if (savedLocal != null) {
            activeDetail = savedLocal
            return
        }
        scope.launch {
            isLoadingDetail = true
            detailError = null
            when (val res = viewModel.fetchXiachufangRecipeDetail(recipeId)) {
                is AppResult.Success -> activeDetail = res.data
                is AppResult.Failure -> detailError = res.error.userMessage
            }
            isLoadingDetail = false
        }
    }

    LaunchedEffect(Unit) {
        runSearch(searchQuery)
    }

    LaunchedEffect(activeTab) {
        if (activeTab == 1 && categoryGroups.isEmpty() && !isLoadingCategories) {
            isLoadingCategories = true
            categoryError = null
            when (val res = viewModel.fetchRecipeCategories()) {
                is AppResult.Success -> categoryGroups = res.data
                is AppResult.Failure -> categoryError = res.error.userMessage
            }
            isLoadingCategories = false
        }
    }

    Dialog(
        onDismissRequest = {
            if (activeDetail != null) {
                activeDetail = null
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = CanvasWhite
        ) {
            val detail = activeDetail
            if (detail != null) {
                RecipeDetailContent(
                    detail = detail.copy(isSaved = detail.id in savedIds),
                    onBack = { activeDetail = null },
                    onToggleSave = { viewModel.toggleSaveRecipe(detail) },
                    onLogToDiet = {
                        onLogRecipeToDiet(detail)
                        activeDetail = null
                        onDismiss()
                    },
                    onZoomImage = { zoomedImageUrl = it }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("recipe_explorer_close_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                            }
                            Column {
                                Text("下厨房菜谱库", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text("实时搜菜谱 · 食材步骤图文 · 一键记入饮食", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        DayOsStatusBadge("已收藏 ${savedRecipes.size}", MintDeep, MintSoft)
                    }

                    DayOsSegmentedTabs(
                        tabs = listOf("搜菜谱", "官方分类", "我的收藏 (${savedRecipes.size})"),
                        selectedIndex = activeTab,
                        onSelect = { activeTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )

                    if (isLoadingDetail) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MintPrimary)
                                Text("正在加载菜谱食材与图文步骤...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    detailError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDanger,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    when (activeTab) {
                        0 -> {
                            // Search Bar + Quick Diet Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("输入菜名或食材，如：红烧肉 / 鸡胸肉 / 番茄鸡蛋") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { runSearch(searchQuery) }),
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MintDeep) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("recipe_search_input")
                                )
                                Surface(
                                    onClick = { runSearch(searchQuery) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MintPrimary,
                                    modifier = Modifier.testTag("recipe_search_submit_btn")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("搜索", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                }
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                items(
                                    listOf("减脂鸡胸肉", "快手早餐", "低脂汤", "清炒时蔬", "高蛋白牛肉", "红烧肉", "蛋炒饭", "轻食沙拉")
                                ) { tag ->
                                    Surface(
                                        onClick = { runSearch(tag) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (searchQuery == tag) MintSoft else CardWhite,
                                        border = BorderStroke(1.dp, if (searchQuery == tag) MintPrimary else CardBorder)
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (searchQuery == tag) MintDeep else TextSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            when {
                                isSearching -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = MintPrimary)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text("正在从下厨房搜索「$searchQuery」...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                                searchError != null -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(searchError!!, style = MaterialTheme.typography.bodyMedium, color = StatusDanger)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            DayOsPrimaryButton(text = "重新搜索", onClick = { runSearch(searchQuery) })
                                        }
                                    }
                                }
                                searchResults.isEmpty() -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("未找到相关菜谱，试试换一个食材关键词", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                                    }
                                }
                                else -> {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(searchResults, key = { it.id }) { card ->
                                            RecipeSearchCardRow(
                                                card = card,
                                                isSaved = card.id in savedIds,
                                                onClick = { openRecipeDetail(card.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            when {
                                isLoadingCategories -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = MintPrimary)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text("正在加载下厨房官方分类树...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                                categoryError != null -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(categoryError!!, style = MaterialTheme.typography.bodyMedium, color = StatusDanger)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            DayOsPrimaryButton(
                                                text = "重试加载分类",
                                                onClick = {
                                                    scope.launch {
                                                        isLoadingCategories = true
                                                        categoryError = null
                                                        when (val r = viewModel.fetchRecipeCategories(forceRefresh = true)) {
                                                            is AppResult.Success -> categoryGroups = r.data
                                                            is AppResult.Failure -> categoryError = r.error.userMessage
                                                        }
                                                        isLoadingCategories = false
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                categoryGroups.isNotEmpty() -> {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(categoryGroups.indices.toList()) { idx ->
                                            val g = categoryGroups[idx]
                                            val selected = idx == selectedGroupIndex
                                            Surface(
                                                onClick = { selectedGroupIndex = idx },
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (selected) MintPrimary else CardWhite,
                                                border = BorderStroke(1.dp, if (selected) MintPrimary else CardBorder)
                                            ) {
                                                Text(
                                                    text = "${g.name} (${g.categories.size})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) Color.White else TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                                )
                                            }
                                        }
                                    }
                                    val activeGroup = categoryGroups.getOrNull(selectedGroupIndex) ?: categoryGroups.first()
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(16.dp)
                                    ) {
                                        item {
                                            Text(
                                                text = "${activeGroup.name} · 点击任意分类即刻搜菜谱",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                activeGroup.categories.forEach { cat ->
                                                    Surface(
                                                        onClick = { runSearch(cat.name) },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = CardWhite,
                                                        border = BorderStroke(1.dp, CardBorder)
                                                    ) {
                                                        Text(
                                                            text = cat.name,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TextPrimary,
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            if (savedRecipes.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("还没有收藏本地菜谱", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("在搜菜谱中点开任意菜谱点击「收藏」，即可离线查看做法与食材。", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(savedRecipes, key = { it.id }) { recipe ->
                                        RecipeSearchCardRow(
                                            card = RecipeSearchCard(
                                                id = recipe.id,
                                                name = recipe.name,
                                                description = recipe.description.ifBlank { "约 ${recipe.estimatedKcal} kcal · ${recipe.steps.size} 步" },
                                                author = recipe.authorName,
                                                coverUrl = recipe.coverUrl,
                                                ingredientCount = recipe.ingredients.size
                                            ),
                                            isSaved = true,
                                            onClick = { activeDetail = recipe }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Fullscreen image zoom lightbox
    zoomedImageUrl?.let { url ->
        Dialog(
            onDismissRequest = { zoomedImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { zoomedImageUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "放大查看菜谱图片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { zoomedImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "关闭预览", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun RecipeSearchCardRow(
    card: RecipeSearchCard,
    isSaved: Boolean,
    onClick: () -> Unit
) {
    DayOsCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.testTag("recipe_card_${card.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MintSoft),
                contentAlignment = Alignment.Center
            ) {
                if (card.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = card.coverUrl,
                        contentDescription = card.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = MintDeep)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSaved) {
                        Icon(
                            Icons.Default.Bookmark,
                            contentDescription = "已收藏",
                            tint = MintPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "厨友 ${card.author} · ${card.ingredientCount} 种食材",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (card.description.isNotBlank()) {
                    Text(
                        text = card.description.replace("\n", " "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipeDetailContent(
    detail: RecipeDetail,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onLogToDiet: () -> Unit,
    onZoomImage: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回列表", tint = TextPrimary)
                }
                Text(
                    text = detail.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.testTag("recipe_detail_save_btn")
            ) {
                Icon(
                    imageVector = if (detail.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (detail.isSaved) "取消收藏" else "收藏菜谱",
                    tint = if (detail.isSaved) MintPrimary else TextSecondary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero cover + summary
            item {
                DayOsCard(contentPadding = PaddingValues(0.dp)) {
                    if (detail.coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = detail.coverUrl,
                            contentDescription = detail.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clickable { onZoomImage(detail.coverUrl) }
                        )
                    }
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(detail.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DayOsStatusBadge("约 ${detail.estimatedKcal} kcal/份", StatusWarn, StatusWarnBg)
                            DayOsStatusBadge("${detail.ingredients.size} 种食材", MintDeep, MintSoft)
                            DayOsStatusBadge("${detail.steps.size} 步做法", SkyDeep, SkySoft)
                        }
                        Text(
                            text = "作者：${detail.authorName}${if (detail.authorLocation.isNotBlank()) " · ${detail.authorLocation}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        if (detail.description.isNotBlank()) {
                            Text(detail.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }

            // Ingredients table
            item {
                DayOsCard {
                    Text("用料清单 (${detail.ingredients.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    if (detail.ingredients.isEmpty()) {
                        Text("该菜谱未单独标注用料表", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        detail.ingredients.forEachIndexed { idx, ing ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ing.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(
                                    text = ing.amount.ifBlank { "适量" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MintDeep
                                )
                            }
                            if (idx < detail.ingredients.lastIndex) {
                                HorizontalDivider(color = CardBorder.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }

            // Cooking steps
            item {
                Text("做法步骤 (${detail.steps.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(detail.steps, key = { it.index }) { step ->
                DayOsCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MintPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${step.index}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (step.text.isNotBlank()) {
                                Text(step.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            val img = step.imageUrl.ifBlank { step.photo800Url }
                            if (img.isNotBlank()) {
                                AsyncImage(
                                    model = img,
                                    contentDescription = "步骤 ${step.index} 配图",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onZoomImage(step.photo800Url.ifBlank { img }) }
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Bottom persistent CTA bar
        Surface(
            color = CardWhite,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DayOsSecondaryButton(
                    text = if (detail.isSaved) "已收藏到本地" else "收藏菜谱",
                    icon = if (detail.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    onClick = onToggleSave,
                    modifier = Modifier.weight(1f)
                )
                DayOsPrimaryButton(
                    text = "记入今日饮食 (${detail.estimatedKcal}kcal)",
                    icon = Icons.Default.LocalFireDepartment,
                    onClick = onLogToDiet,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("recipe_log_to_diet_btn")
                )
            }
        }
    }
}
