package com.motologic.garage.data.local

import com.motologic.garage.data.model.ServiceRecord
import com.motologic.garage.data.model.ServiceRecordSource
import com.motologic.garage.data.model.Vehicle
import com.motologic.garage.data.model.VehicleBodyType
import com.motologic.garage.data.model.VehicleComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GarageEntityMapperTest {

    @Test
    fun `Vehicle round-trips accurately through VehicleEntity`() {
        val original = Vehicle(
            id = "veh-001",
            brand = "Honda",
            model = "Vario 160",
            plateNumber = "AB 2050 GG",
            bodyType = VehicleBodyType.MATIC_COMPACT,
            odometerKm = 16_480,
        )

        val entity = original.toEntity(userId = "user-abc", updatedAtMillis = 1_766_800_000_000L)
        assertEquals("user-abc", entity.userId)
        assertEquals("MATIC_COMPACT", entity.bodyType)
        assertEquals(1_766_800_000_000L, entity.updatedAtMillis)

        val mappedBack = entity.toDomain()
        assertEquals(original, mappedBack)
    }

    @Test
    fun `VehicleEntity falls back to MATIC_COMPACT on unknown bodyType`() {
        val entity = VehicleEntity(
            id = "veh-legacy",
            userId = "user-abc",
            brand = "Yamaha",
            model = "Custom",
            plateNumber = "B 1234 XY",
            bodyType = "UNKNOWN_TYPE",
            odometerKm = -50,
            updatedAtMillis = 0L,
        )

        val mapped = entity.toDomain()
        assertEquals(VehicleBodyType.MATIC_COMPACT, mapped.bodyType)
        assertEquals(0, mapped.odometerKm)
    }

    @Test
    fun `VehicleComponent round-trips accurately through ComponentEntity`() {
        val original = VehicleComponent(
            id = "comp-oli",
            vehicleId = "veh-001",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 14_500,
            lastServiceDateMillis = 1_766_000_000_000L,
            intervalKm = 2_000,
            intervalMonths = 2,
        )

        val entity = original.toEntity()
        assertEquals("veh-001", entity.vehicleId)
        assertEquals(original, entity.toDomain())
    }

    @Test
    fun `ServiceRecord preserves WORKSHOP_SYNC source and externalTransactionId through ServiceRecordEntity`() {
        val synced = ServiceRecord(
            id = "rec-sync-1",
            vehicleId = "veh-001",
            dateMillis = 1_766_500_000_000L,
            odometerKm = 16_000,
            serviceType = "Ganti Oli + Servis CVT",
            providerName = "MotoLogic Workshop Pusat",
            isWorkshop = true,
            cost = 145_000L,
            notes = "Oli SPX2 1x; Jasa CVT 1x",
            source = ServiceRecordSource.WORKSHOP_SYNC,
            externalTransactionId = "tx-99887766",
        )

        val entity = synced.toEntity()
        assertEquals("WORKSHOP_SYNC", entity.source)
        assertEquals("tx-99887766", entity.externalTransactionId)
        assertEquals(synced, entity.toDomain())

        val manual = ServiceRecord(
            id = "rec-manual-1",
            vehicleId = "veh-001",
            dateMillis = 1_766_400_000_000L,
            odometerKm = 15_000,
            serviceType = "Ganti Busi",
            providerName = "Catat Mandiri",
            isWorkshop = false,
            cost = 25_000L,
            notes = "",
            source = ServiceRecordSource.MANUAL,
            externalTransactionId = null,
        )
        val manualMapped = manual.toEntity().toDomain()
        assertEquals(ServiceRecordSource.MANUAL, manualMapped.source)
        assertNull(manualMapped.externalTransactionId)
        assertTrue(!manualMapped.isWorkshop)
    }
}
