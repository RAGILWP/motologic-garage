package com.motologic.garage.data.util

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Memetakan exception teknis Supabase/network menjadi pesan ramah pengguna berbahasa Indonesia.
 */
object ErrorMessageMapper {

    fun map(error: Throwable, fallback: String): String {
        val raw = error.message?.trim().orEmpty()
        val lowered = raw.lowercase()

        return when {
            error is UnknownHostException ||
                error is ConnectException ||
                lowered.contains("unable to resolve host") ||
                lowered.contains("failed to connect") ||
                lowered.contains("network is unreachable") ->
                "Tidak dapat terhubung ke server. Periksa koneksi internet Anda lalu coba lagi."

            error is SocketTimeoutException || lowered.contains("timeout") ->
                "Koneksi ke server terlalu lama (timeout). Silakan coba lagi."

            lowered.contains("invalid login credentials") || lowered.contains("invalid_credentials") ->
                "Email atau password salah. Silakan periksa kembali."

            lowered.contains("email not confirmed") ->
                "Email belum diverifikasi. Silakan cek kotak masuk email Anda terlebih dahulu."

            lowered.contains("user already registered") || lowered.contains("already been registered") ->
                "Email ini sudah terdaftar. Silakan pindah ke tab Masuk."

            lowered.contains("password should be at least") || lowered.contains("weak_password") ->
                "Password terlalu lemah. Gunakan minimal 6 karakter."

            lowered.contains("rate limit") || lowered.contains("too many requests") ->
                "Terlalu banyak percobaan. Tunggu beberapa saat lalu coba lagi."

            lowered.contains("row-level security") ||
                lowered.contains("permission denied") ||
                lowered.contains("42501") ->
                "Akses data ditolak oleh kebijakan keamanan server. Pastikan akun Anda aktif dan skema RLS sudah diterapkan."

            lowered.contains("42p01") ||
                (lowered.contains("relation") && lowered.contains("does not exist")) ||
                lowered.contains("could not find the table") ->
                "Tabel database Garage belum tersedia di Supabase. Jalankan skrip supabase_garage_schema.sql terlebih dahulu."

            lowered.contains("23505") || lowered.contains("duplicate key") ->
                "Data tersebut sudah tercatat sebelumnya."

            lowered.contains("mode offline") || lowered.contains("mode fallback") ->
                raw

            else -> fallback
        }
    }
}
