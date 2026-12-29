package com.motologic.garage.domain

/**
 * Pemformat dan pembanding plat nomor kendaraan Indonesia secara otomatis (huruf besar + spasi rapi).
 * Contoh:
 * - "ab1234cd" -> "AB 1234 CD"
 * - "b  4192kmr" -> "B 4192 KMR"
 * - "d123a" -> "D 123 A"
 */
object PlateNumberFormatter {

    private val PLATE_PATTERN = Regex("^([A-Z]{1,2})([0-9]{1,4})([A-Z]{0,3})$")

    fun format(raw: String): String {
        val compact = compactKey(raw).take(9)

        if (compact.isBlank()) return ""

        val match = PLATE_PATTERN.matchEntire(compact)
        if (match != null) {
            val prefix = match.groupValues[1]
            val number = match.groupValues[2]
            val suffix = match.groupValues[3]
            return listOf(prefix, number, suffix)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }

        // Fallback saat user masih mengetik sebagian (misal baru kode wilayah "AB")
        return raw.uppercase()
            .replace(Regex("[^A-Z0-9\\s]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(12)
    }

    /**
     * Menghasilkan kunci plat nomor tanpa spasi & simbol untuk pencocokan silang
     * antara MotoLogic Garage dan nota transaksi MotoLogic Workshop.
     */
    fun compactKey(raw: String?): String = raw
        .orEmpty()
        .uppercase()
        .replace(Regex("[^A-Z0-9]"), "")

    fun isSamePlate(first: String?, second: String?): Boolean {
        val left = compactKey(first)
        val right = compactKey(second)
        return left.isNotBlank() && left == right
    }
}
