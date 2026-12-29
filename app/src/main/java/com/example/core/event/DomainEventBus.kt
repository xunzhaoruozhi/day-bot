package com.example.core.event

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Cross-module domain events allowing independent modules (Home, Plan, Body, Tasks, Assets, AI)
 * to react to state mutations without tight compile-time coupling.
 */
sealed interface DomainEvent {
    data class ProfileUpdated(val name: String) : DomainEvent
    data class BodyMetricRecorded(val localDate: String, val weightTenthKg: Int) : DomainEvent
    data class TaskCompletionChanged(val taskId: String, val completed: Boolean) : DomainEvent
    data class PlanVersionUpdated(val planId: String, val newVersionCode: Int) : DomainEvent
    data class TransactionRecorded(val transactionId: String, val amountCents: Long) : DomainEvent
    data class AiMemoryUpdated(val memoryId: String) : DomainEvent
    data class BackupCreated(val fileName: String) : DomainEvent
}

class DomainEventBus {
    private val _events = MutableSharedFlow<DomainEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<DomainEvent> = _events.asSharedFlow()

    fun emit(event: DomainEvent) {
        _events.tryEmit(event)
    }
}
