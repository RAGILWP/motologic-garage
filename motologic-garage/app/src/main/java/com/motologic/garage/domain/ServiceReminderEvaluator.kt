package com.motologic.garage.domain

import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleComponent

data class ServiceReminderItem(
    val vehicleId: String,
    val vehicleName: String,
    val plateNumber: String,
    val componentName: String,
    val healthPercent: Int,
    val remainingKm: Int,
)

data class ServiceReminderSummary(
    val dueItems: List<ServiceReminderItem>,
    val thresholdPercent: Int,
) {
    val hasDueComponents: Boolean
        get() = dueItems.isNotEmpty()

    val notificationTitle: String
        get() = when {
            dueItems.isEmpty() -> "Pengingat Servis MotoLogic Aktif"
            dueItems.size == 1 -> "Waktunya Servis ${dueItems.first().componentName}"
            else -> "${dueItems.size} Komponen Motor Perlu Perhatian"
        }

    val notificationBody: String
        get() {
            if (dueItems.isEmpty()) {
                return "Semua komponen motor Anda masih di atas ambang $thresholdPercent%. Tetap pantau odometer secara berkala."
            }
            val topItems = dueItems.take(3).joinToString("\n") { item ->
                val kmNote = if (item.remainingKm > 0) "sisa ${item.remainingKm} km" else "terlewat ${-item.remainingKm} km"
                "• ${item.vehicleName} (${item.plateNumber}): ${item.componentName} ${item.healthPercent}% ($kmNote)"
            }
            val remainingCount = dueItems.size - 3
            return if (remainingCount > 0) {
                "$topItems\n+$remainingCount komponen lainnya perlu dicek."
            } else {
                topItems
            }
        }
}

/**
 * Evaluator murni (tanpa dependensi Android) untuk mendeteksi komponen motor
 * yang persentase kesehatannya <= [thresholdPercent].
 */
object ServiceReminderEvaluator {

    fun evaluate(
        vehicles: List<Vehicle>,
        components: List<VehicleComponent>,
        thresholdPercent: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): ServiceReminderSummary {
        val clampedThreshold = thresholdPercent.coerceIn(0, 100)
        if (vehicles.isEmpty() || components.isEmpty()) {
            return ServiceReminderSummary(
                dueItems = emptyList(),
                thresholdPercent = clampedThreshold,
            )
        }

        val vehicleById = vehicles.associateBy { it.id }
        val dueItems = components.mapNotNull { component ->
            val vehicle = vehicleById[component.vehicleId] ?: return@mapNotNull null
            val report = ComponentHealthCalculator.evaluate(
                component = component,
                currentOdometerKm = vehicle.odometerKm,
                nowMillis = nowMillis,
            )
            if (report.healthPercent <= clampedThreshold) {
                ServiceReminderItem(
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.fullName,
                    plateNumber = vehicle.plateNumber,
                    componentName = component.name,
                    healthPercent = report.healthPercent,
                    remainingKm = report.remainingKm,
                )
            } else {
                null
            }
        }.sortedWith(compareBy<ServiceReminderItem> { it.healthPercent }.thenBy { it.remainingKm })

        return ServiceReminderSummary(
            dueItems = dueItems,
            thresholdPercent = clampedThreshold,
        )
    }
}
