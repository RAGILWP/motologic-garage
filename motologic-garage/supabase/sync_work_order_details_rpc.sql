-- ============================================================================
-- MOTOLOGIC GARAGE — SINKRONISASI DETAIL WORK ORDER (KELUHAN, CATATAN & MEKANIK)
-- Jalankan skrip ini di Supabase SQL Editor (idempoten & non-destruktif).
-- ============================================================================

-- 1. Tambah kolom opsional pada public.garage_service_records
ALTER TABLE public.garage_service_records
    ADD COLUMN IF NOT EXISTS complaint text,
    ADD COLUMN IF NOT EXISTS mechanic_notes text,
    ADD COLUMN IF NOT EXISTS mechanic_name text;

-- 2. RPC SECURITY DEFINER untuk mengambil detail Work Order terkait transaksi milik pengendara
--    Aman untuk Multi-Tenant:
--    - Hanya mengembalikan baris milik user (wo.created_by = auth.uid())
--      ATAU plat nomor transaksi/WO cocok (normalisasi) dengan motor user di garage_vehicles.
--    - Tidak perlu membuka RLS SELECT langsung pada public.profiles.
CREATE OR REPLACE FUNCTION public.get_rider_work_order_details(
    p_transaction_ids uuid[]
)
RETURNS TABLE (
    transaction_id uuid,
    complaint text,
    mechanic_notes text,
    mechanic_name text,
    updated_at timestamptz
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT DISTINCT ON (wo.transaction_id)
        wo.transaction_id,
        nullif(trim(coalesce(wo.complaint, '')), '') AS complaint,
        nullif(trim(coalesce(wo.notes, '')), '') AS mechanic_notes,
        nullif(trim(coalesce(p.full_name, '')), '') AS mechanic_name,
        wo.updated_at
    FROM public.work_orders wo
    LEFT JOIN public.transactions t
        ON t.id = wo.transaction_id
    LEFT JOIN public.profiles p
        ON p.id = wo.mechanic_id
    WHERE auth.uid() IS NOT NULL
      AND wo.transaction_id IS NOT NULL
      AND wo.transaction_id = ANY(coalesce(p_transaction_ids, ARRAY[]::uuid[]))
      AND (
          wo.created_by = auth.uid()
          OR EXISTS (
              SELECT 1
              FROM public.garage_vehicles gv
              WHERE gv.user_id = auth.uid()
                AND public.normalize_plate_number(gv.plate_number) <> ''
                AND public.normalize_plate_number(gv.plate_number) =
                    public.normalize_plate_number(coalesce(nullif(trim(t.nopol), ''), wo.nopol))
          )
      )
    ORDER BY wo.transaction_id, wo.updated_at DESC NULLS LAST;
$$;

REVOKE ALL ON FUNCTION public.get_rider_work_order_details(uuid[]) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_rider_work_order_details(uuid[]) TO authenticated;
