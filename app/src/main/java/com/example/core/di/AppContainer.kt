package com.example.core.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.ai.channel.ChannelBridgeClient
import com.example.ai.contract.AiAgentEngine
import com.example.ai.contract.ContextAssembler
import com.example.ai.contract.ModelAdapter
import com.example.ai.contract.ToolPermissionGuard
import com.example.ai.contract.ToolRegistry
import com.example.ai.contract.VectorStore
import com.example.ai.harness.AgentHarnessEngine
import com.example.ai.harness.DayOsHarnessToolRegistrar
import com.example.ai.permission.LocalToolPermissionGuard
import com.example.ai.stub.LocalContextAssembler
import com.example.ai.stub.LocalKeywordVectorStore
import com.example.ai.stub.RealHttpModelAdapter
import com.example.ai.tool.CreateTaskTool
import com.example.ai.tool.DefaultToolRegistry
import com.example.ai.tool.ReadAssetSummaryTool
import com.example.ai.tool.ReadBodySummaryTool
import com.example.ai.tool.ReadPlanStatusTool
import com.example.ai.tool.RecordExpenseTool
import com.example.core.database.DayOsDatabase
import com.example.core.datastore.AppPreferencesStore
import com.example.core.device.AndroidDeviceController
import com.example.core.event.DomainEventBus
import com.example.core.hardware.GpsWorkoutTracker
import com.example.core.hardware.HealthNotificationHelper
import com.example.core.hardware.StepAndMotionMonitor
import com.example.core.network.XiachufangRecipeClient
import com.example.core.security.AndroidKeystoreSecretStore
import com.example.core.security.LocalSecretStore
import com.example.data.repository.LocalAiSettingsRepository
import com.example.data.repository.LocalAssetRepository
import com.example.data.repository.LocalBodyRepository
import com.example.data.repository.LocalExtensionRepository
import com.example.data.repository.LocalPlanRepository
import com.example.data.repository.LocalProfileRepository
import com.example.data.repository.LocalTaskRepository
import com.example.data.seed.InitialLocalSeed
import com.example.domain.repository.AiSettingsRepository
import com.example.domain.repository.AssetRepository
import com.example.domain.repository.BodyRepository
import com.example.domain.repository.ExtensionRepository
import com.example.domain.repository.PlanRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecase.ApplyPlanMaintenanceUseCase
import com.example.domain.usecase.CreateTaskUseCase
import com.example.domain.usecase.EvaluatePlanAdjustmentUseCase
import com.example.domain.usecase.RecordTransactionUseCase
import com.example.domain.usecase.ToggleTaskWithPlanSyncUseCase
import com.example.domain.usecase.UpdateBodyMeasurementUseCase
import com.example.viewmodel.DayOsViewModel
import kotlinx.coroutines.CoroutineScope

/**
 * Manual dependency injection container for Day OS.
 * Wires local infrastructure, native Android device controller, independent domain repositories,
 * use cases, and the unified Harness AI Agent + Tool Registry.
 */
class AppContainer(
    context: Context,
    inMemoryDb: Boolean = false
) {
    val appContext: Context = context.applicationContext

    val eventBus: DomainEventBus = DomainEventBus()
    val preferencesStore: AppPreferencesStore = AppPreferencesStore(appContext)
    val secretStore: LocalSecretStore = AndroidKeystoreSecretStore(appContext)
    val deviceController: AndroidDeviceController = AndroidDeviceController(appContext)
    val channelBridgeClient: ChannelBridgeClient = ChannelBridgeClient(secretStore)
    val xiachufangRecipeClient: XiachufangRecipeClient = XiachufangRecipeClient()

    val database: DayOsDatabase = if (inMemoryDb) {
        DayOsDatabase.buildInMemory(appContext)
    } else {
        DayOsDatabase.build(appContext)
    }

    val initialSeed: InitialLocalSeed = InitialLocalSeed(
        database = database,
        preferencesStore = preferencesStore,
        secretStore = secretStore
    )

    // Domain Repositories (strictly local, zero server dependency)
    val profileRepository: ProfileRepository = LocalProfileRepository(
        dao = database.profileAndModuleDao(),
        bodyDao = database.bodyAndSleepDao(),
        eventBus = eventBus
    )
    val healthNotificationHelper: HealthNotificationHelper = HealthNotificationHelper(appContext)

    fun createGpsWorkoutTracker(scope: CoroutineScope): GpsWorkoutTracker =
        GpsWorkoutTracker(appContext, scope)

    fun createStepAndMotionMonitor(
        onAutoMovementDetected: (stepsDelta: Int, nowEpochMs: Long) -> Unit
    ): StepAndMotionMonitor = StepAndMotionMonitor(appContext, onAutoMovementDetected)

    val bodyRepository: BodyRepository = LocalBodyRepository(
        dao = database.bodyAndSleepDao(),
        profileDao = database.profileAndModuleDao(),
        preferencesStore = preferencesStore,
        eventBus = eventBus
    )
    val planRepository: PlanRepository = LocalPlanRepository(
        dao = database.planDao()
    )
    val taskRepository: TaskRepository = LocalTaskRepository(
        dao = database.taskAndHabitDao()
    )
    val assetRepository: AssetRepository = LocalAssetRepository(
        dao = database.assetDao(),
        preferencesStore = preferencesStore
    )
    val aiSettingsRepository: AiSettingsRepository = LocalAiSettingsRepository(
        context = appContext,
        dao = database.aiAndBackupDao(),
        preferencesStore = preferencesStore,
        secretStore = secretStore,
        eventBus = eventBus
    )

    val extensionRepository: ExtensionRepository = LocalExtensionRepository(
        dao = database.extensionModulesDao()
    )

    // Pure Domain UseCases
    val recordTransactionUseCase = RecordTransactionUseCase(assetRepository, eventBus)
    val evaluatePlanAdjustmentUseCase = EvaluatePlanAdjustmentUseCase()
    val applyPlanMaintenanceUseCase = ApplyPlanMaintenanceUseCase(planRepository, eventBus)
    val updateBodyMeasurementUseCase = UpdateBodyMeasurementUseCase(bodyRepository)
    val toggleTaskWithPlanSyncUseCase = ToggleTaskWithPlanSyncUseCase(taskRepository, planRepository, eventBus)
    val createTaskUseCase = CreateTaskUseCase(taskRepository)

    // Unified Harness AI Infrastructure (shared by AI Cabin, Global AI Dispatch, and Lookout)
    val permissionGuard: ToolPermissionGuard = LocalToolPermissionGuard(aiSettingsRepository)
    val modelAdapter: ModelAdapter = RealHttpModelAdapter(secretStore)
    val vectorStore: VectorStore = LocalKeywordVectorStore(aiSettingsRepository, modelAdapter, preferencesStore)
    val contextAssembler: ContextAssembler = LocalContextAssembler(vectorStore, aiSettingsRepository)

    val toolRegistry: ToolRegistry = DefaultToolRegistry(permissionGuard).apply {
        register(ReadBodySummaryTool(profileRepository, bodyRepository))
        register(ReadPlanStatusTool(planRepository))
        register(ReadAssetSummaryTool(assetRepository))
        register(CreateTaskTool(createTaskUseCase))
        register(RecordExpenseTool(recordTransactionUseCase, assetRepository))
        DayOsHarnessToolRegistrar.registerAll(
            context = appContext,
            registry = this,
            deviceController = deviceController,
            bodyRepository = bodyRepository,
            taskRepository = taskRepository,
            assetRepository = assetRepository,
            extensionRepository = extensionRepository,
            aiSettingsRepository = aiSettingsRepository,
            channelBridgeClient = channelBridgeClient,
            secretStore = secretStore,
            xiachufangRecipeClient = xiachufangRecipeClient
        )
    }

    val aiAgentEngine: AiAgentEngine = AgentHarnessEngine(
        context = appContext,
        aiSettingsRepository = aiSettingsRepository,
        profileRepository = profileRepository,
        taskRepository = taskRepository,
        toolRegistry = toolRegistry,
        contextAssembler = contextAssembler,
        modelAdapter = modelAdapter
    )

    fun dayOsViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DayOsViewModel::class.java)) {
                return DayOsViewModel(this@AppContainer) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
