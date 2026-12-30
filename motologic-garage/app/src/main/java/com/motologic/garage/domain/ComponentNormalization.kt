package com.motologic.garage.domain

import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.data.model.WorkshopServicedComponentUpdate
import com.motologic.garage.data.util.IsoTimestampParser

data class ComponentNormalizationDiff(
    val normalized: List<VehicleComponent>,
    val renamedComponents: List<VehicleComponent>,
    val removedComponentIds: List<String>,
) {
    val hasChanges: Boolean
        get() = renamedComponents.isNotEmpty() || removedComponentIds.isNotEmpty()
}

data class ServicedComponentsSyncDiff(
    val updatedComponents: List<VehicleComponent>,
    val changedComponents: List<VehicleComponent>,
    val maxAppliedOdometerKm: Int? = null,
) {
    val hasChanges: Boolean
        get() = changedComponents.isNotEmpty()
}

/**
 * Mengecek apakah sebuah [WorkshopServicedComponentUpdate] milik kendaraan [vehicle]
 * baik melalui kecocokan `vehicleId` (case-insensitive) maupun normalisasi plat nomor.
 */
fun isServicedUpdateForVehicle(
    update: WorkshopServicedComponentUpdate,
    vehicle: Vehicle,
): Boolean {
    val updateVehicleId = update.vehicleId?.trim()?.takeIf { it.isNotBlank() }
    if (updateVehicleId != null && updateVehicleId.equals(vehicle.id.trim(), ignoreCase = true)) {
        return true
    }
    val updatePlate = update.nopol.trim()
    if (updatePlate.isNotBlank() && PlateNumberFormatter.isSamePlate(updatePlate, vehicle.plateNumber)) {
        return true
    }
    return false
}

/**
 * Menentukan apakah motor bertipe non-matic (Trail, Sport, atau Bebek) sehingga
 * komponen transmisi harus berupa "Rantai & Gir" (bukan "CVT" / "V-Belt" / "Oli Gardan").
 */
fun isNonMaticVehicle(vehicle: Vehicle): Boolean {
    val detected = detectMotorcycleBodyType(vehicle.brand, vehicle.model)
    if (
        detected == MotorcycleBodyType.TRAIL ||
        detected == MotorcycleBodyType.SPORT ||
        detected == MotorcycleBodyType.BEBEK
    ) {
        return true
    }

    val combined = "${vehicle.brand} ${vehicle.model}".lowercase()
    val explicitlyMaticName = listOf(
        "beat", "vario", "scoopy", "genio", "mio", "fazzio", "filano", "gear",
        "nmax", "n-max", "pcx", "adv", "aerox", "lexi", "xmax", "x-max", "stylo",
    ).any { combined.contains(it) }

    if (explicitlyMaticName) return false

    return vehicle.bodyType == VehicleBodyType.TRAIL ||
        vehicle.bodyType == VehicleBodyType.SPORT ||
        vehicle.bodyType == VehicleBodyType.UNDERBONE
}

private fun isCvtOrVBeltName(name: String): Boolean {
    val lower = name.trim().lowercase()
    return lower.contains("cvt") ||
        lower.contains("v-belt") ||
        lower.contains("vbelt") ||
        lower.contains("v belt")
}

private fun isPureChainName(name: String): Boolean {
    val lower = name.trim().lowercase()
    return (lower.contains("rantai") || lower.contains("chain")) && !isCvtOrVBeltName(lower)
}

private fun isOliGardanName(name: String): Boolean {
    val lower = name.trim().lowercase()
    return lower.contains("oli gardan") || lower.contains("gardan") || lower.contains("gear oil")
}

/**
 * Fungsi murni untuk auto-koreksi nama komponen bawaan lama sesuai tipe bodi motor aktif:
 * - Trail / Sport / Bebek (mis. Yamaha WR 155, KLX, CRF, CBR, Supra):
 *   - Komponen mengandung "CVT" / "V-Belt" otomatis diubah menjadi "Rantai & Gir" (tanpa duplikat).
 *   - Komponen "Oli Gardan" dihapus karena tidak relevan untuk motor non-matic.
 * - Skutik / Maxi (mis. Honda Vario 160, Yamaha NMAX 155): tidak diubah.
 */
fun normalizeComponentsForBodyType(
    vehicle: Vehicle,
    components: List<VehicleComponent>,
): List<VehicleComponent> = diffComponentsForBodyType(vehicle, components).normalized

fun diffComponentsForBodyType(
    vehicle: Vehicle,
    components: List<VehicleComponent>,
): ComponentNormalizationDiff {
    if (components.isEmpty() || !isNonMaticVehicle(vehicle)) {
        return ComponentNormalizationDiff(
            normalized = components,
            renamedComponents = emptyList(),
            removedComponentIds = emptyList(),
        )
    }

    var hasRantaiComponent = components.any { isPureChainName(it.name) }
    val normalized = mutableListOf<VehicleComponent>()
    val renamed = mutableListOf<VehicleComponent>()
    val removedIds = mutableListOf<String>()

    for (comp in components) {
        when {
            isOliGardanName(comp.name) -> {
                removedIds.add(comp.id)
            }
            isCvtOrVBeltName(comp.name) -> {
                if (hasRantaiComponent) {
                    removedIds.add(comp.id)
                } else {
                    val converted = comp.copy(
                        name = "Rantai & Gir",
                        category = "transmisi",
                    )
                    normalized.add(converted)
                    renamed.add(converted)
                    hasRantaiComponent = true
                }
            }
            else -> {
                normalized.add(comp)
            }
        }
    }

    return ComponentNormalizationDiff(
        normalized = normalized.toList(),
        renamedComponents = renamed.toList(),
        removedComponentIds = removedIds.toList(),
    )
}

/**
 * Fungsi murni pencocokan & pembaruan otomatis komponen motor berdasarkan
 * data Work Order selesai dari bengkel (`get_rider_serviced_component_updates()`).
 * Idempoten: hanya memperbarui jika `update.odometerKm` lebih besar dari `component.lastServiceKm`.
 */
fun matchAndApplyServicedComponents(
    components: List<VehicleComponent>,
    updates: List<WorkshopServicedComponentUpdate>,
    nowMillis: Long = System.currentTimeMillis(),
): List<VehicleComponent> =
    applyServicedComponentsWithDiff(
        components = components,
        updates = updates,
        nowMillis = nowMillis,
    ).updatedComponents

fun applyServicedComponentsWithDiff(
    components: List<VehicleComponent>,
    updates: List<WorkshopServicedComponentUpdate>,
    nowMillis: Long = System.currentTimeMillis(),
): ServicedComponentsSyncDiff {
    if (components.isEmpty() || updates.isEmpty()) {
        return ServicedComponentsSyncDiff(
            updatedComponents = components,
            changedComponents = emptyList(),
            maxAppliedOdometerKm = null,
        )
    }

    val currentById = components.associateBy { it.id }.toMutableMap()
    val changedIds = linkedSetOf<String>()
    var maxObservedOdometer: Int? = null

    // Proses kronologis dari yang lama ke terbaru agar odometer/tanggal tertinggi menang
    val orderedUpdates = updates.sortedBy { update ->
        IsoTimestampParser.parseToMillis(update.updatedAt, fallbackMillis = 0L)
    }

    for (update in orderedUpdates) {
        val updateOdometer = update.odometerKm?.takeIf { it > 0 } ?: continue
        val prevMax = maxObservedOdometer
        if (prevMax == null || updateOdometer > prevMax) {
            maxObservedOdometer = updateOdometer
        }

        // Gabungkan label dari servicedComponents DAN bookingItems yang checked != false
        val labels = buildList {
            update.servicedComponents.forEach { raw ->
                val cleaned = raw.trim()
                if (cleaned.isNotBlank()) add(cleaned)
            }
            update.bookingItems.forEach { item ->
                if (item.isChecked) {
                    val cleaned = item.safeName
                    if (cleaned.isNotBlank()) add(cleaned)
                }
            }
        }.distinctBy { it.lowercase() }

        if (labels.isEmpty()) continue

        val updateDateMillis = if (!update.updatedAt.isNullOrBlank()) {
            IsoTimestampParser.parseToMillis(update.updatedAt, fallbackMillis = nowMillis)
        } else {
            nowMillis
        }

        for ((id, comp) in currentById.toMap()) {
            if (!doesComponentMatchServicedLabels(comp, labels)) continue
            if (updateOdometer > comp.lastServiceKm) {
                val nextDateMillis = maxOf(comp.lastServiceDateMillis, updateDateMillis)
                val updatedComp = comp.copy(
                    lastServiceKm = updateOdometer,
                    lastServiceDateMillis = nextDateMillis,
                )
                currentById[id] = updatedComp
                changedIds.add(id)
            }
        }
    }

    val finalComponents = components.map { original -> currentById[original.id] ?: original }
    val changedList = finalComponents.filter { it.id in changedIds }
    return ServicedComponentsSyncDiff(
        updatedComponents = finalComponents,
        changedComponents = changedList,
        maxAppliedOdometerKm = maxObservedOdometer,
    )
}

private fun doesComponentMatchServicedLabels(
    component: VehicleComponent,
    servicedLabels: List<String>,
): Boolean {
    val compName = component.name.trim().lowercase()
    val compCat = component.category.trim().lowercase()
    val compIsOliGardan = isOliGardanName(compName)
    val compIsEngineOil = !compIsOliGardan && (compCat == "pelumas" || compName.contains("oli"))
    val compIsBrake = compCat == "pengereman" || compName.contains("rem")
    val compIsCvt = isCvtOrVBeltName(compName)
    val compIsChain = isPureChainName(compName) || compName.contains("gir")
    val compIsTransmission = compCat == "transmisi" || compIsCvt || compIsChain
    val compIsAirFilter = compCat == "udara" || compName.contains("filter")
    val compIsBattery = compCat == "kelistrikan" || compName.contains("aki") || compName.contains("accu")
    val compIsSparkPlug = compCat == "pengapian" || compName.contains("busi")
    val compIsTire = compCat == "ban" || compName.contains("ban")

    for (rawLabel in servicedLabels) {
        val label = rawLabel.trim().lowercase()
        if (label.isBlank()) continue

        val labelIsOliGardan = isOliGardanName(label)
        val labelIsEngineOil = !labelIsOliGardan && (
            label.contains("oli mesin") ||
                label.contains("ganti oli") ||
                label == "oli" ||
                label.contains("oil") ||
                label.contains("pelumas")
            )
        val labelIsBrake = label.contains("kampas rem") || label.contains("rem") || label.contains("brake")
        val labelIsCvt = isCvtOrVBeltName(label) || label.contains("roller") || label.contains("pulley")
        val labelIsChain = label.contains("rantai") || label.contains("gir") || label.contains("chain")
        val labelIsAirFilter = label.contains("filter udara") || label.contains("air filter") || label.contains("filter")
        val labelIsBattery = label.contains("aki") || label.contains("accu") || label.contains("battery")
        val labelIsSparkPlug = label.contains("busi") || label.contains("spark")
        val labelIsTire = label.contains("ban") || label.contains("tire") || label.contains("tyre")

        val matched = when {
            labelIsOliGardan && compIsOliGardan -> true
            labelIsEngineOil && compIsEngineOil -> true
            labelIsBrake && compIsBrake -> true
            labelIsCvt && (compIsCvt || compIsTransmission) -> true
            labelIsChain && (compIsChain || compIsTransmission) -> true
            labelIsAirFilter && compIsAirFilter -> true
            labelIsBattery && compIsBattery -> true
            labelIsSparkPlug && compIsSparkPlug -> true
            labelIsTire && compIsTire -> true
            label.length >= 3 && (compName.contains(label) || label.contains(compName)) -> true
            else -> false
        }
        if (matched) return true
    }
    return false
}
