package com.motologic.garage.domain

import com.motologic.garage.data.model.VehicleComponent
import com.motologic.garage.ui.components.resolvePartCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorcycleBodyTypeTest {

    @Test
    fun `detects TRAIL category for popular Indonesian trail motorcycles`() {
        assertEquals(MotorcycleBodyType.TRAIL, detectMotorcycleBodyType("Kawasaki", "KLX 150"))
        assertEquals(MotorcycleBodyType.TRAIL, detectMotorcycleBodyType("Honda", "CRF150L"))
        assertEquals(MotorcycleBodyType.TRAIL, detectMotorcycleBodyType("Yamaha", "WR155R"))
        assertEquals(MotorcycleBodyType.TRAIL, detectMotorcycleBodyType("Kawasaki", "D-Tracker 150"))
        assertEquals(MotorcycleBodyType.TRAIL, detectMotorcycleBodyType("Viar", "Cross X Trail"))
    }

    @Test
    fun `detects MAXI category for maxi scooters`() {
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Yamaha", "NMAX 155"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Honda", "PCX 160"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Honda", "ADV 160"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Yamaha", "Aerox 155"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Yamaha", "Lexi LX 155"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Yamaha", "XMAX 250"))
        assertEquals(MotorcycleBodyType.MAXI, detectMotorcycleBodyType("Honda", "Stylo 160"))
    }

    @Test
    fun `detects SPORT category for sport and naked motorcycles`() {
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Yamaha", "Vixion R"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Honda", "CB150R Streetfire"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Honda", "CBR150R"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Yamaha", "R15 Connected"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Yamaha", "R25"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Kawasaki", "Ninja 250"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Suzuki", "GSX-R150"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Yamaha", "MT-15"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Yamaha", "XSR 155"))
        assertEquals(MotorcycleBodyType.SPORT, detectMotorcycleBodyType("Suzuki", "Satria F150"))
    }

    @Test
    fun `detects BEBEK category for underbone motorcycles`() {
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Honda", "Supra X 125"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Honda", "Revo Fit"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Yamaha", "Vega Force"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Yamaha", "Jupiter Z1"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Yamaha", "MX King 150"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Suzuki", "Smash FI"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Honda", "Blade 125"))
        assertEquals(MotorcycleBodyType.BEBEK, detectMotorcycleBodyType("Honda", "Karisma 125"))
    }

    @Test
    fun `detects SKUTIK category and falls back to SKUTIK for unknown models`() {
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Honda", "Beat Deluxe"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Honda", "Vario 160"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Honda", "Scoopy"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Honda", "Genio"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Yamaha", "Mio M3"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Yamaha", "Fazzio"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Yamaha", "Grand Filano"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Yamaha", "Gear 125"))
        assertEquals(MotorcycleBodyType.SKUTIK, detectMotorcycleBodyType("Custom", "Motor Listrik X"))
    }

    @Test
    fun `resolves bounded hotspot coordinates per body type with distinct trail ground clearance`() {
        val oilComponent = VehicleComponent(
            id = "c-oli",
            vehicleId = "veh-1",
            name = "Oli Mesin",
            category = "pelumas",
            lastServiceKm = 1_000,
            lastServiceDateMillis = 0L,
            intervalKm = 2_000,
            intervalMonths = 2,
        )

        MotorcycleBodyType.entries.forEach { bodyType ->
            val coord = resolvePartCoordinate(bodyType, oilComponent)
            assertTrue(coord.xPercent in 0.1f..0.9f)
            assertTrue(coord.yPercent in 0.1f..0.9f)
        }

        // Mesin Trail memiliki ground clearance lebih tinggi (yPercent lebih kecil) dibanding Skutik
        val trailOil = resolvePartCoordinate(MotorcycleBodyType.TRAIL, oilComponent)
        val skutikOil = resolvePartCoordinate(MotorcycleBodyType.SKUTIK, oilComponent)
        assertTrue(trailOil.yPercent < skutikOil.yPercent)
    }
}
