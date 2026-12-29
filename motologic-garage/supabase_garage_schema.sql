-- ============================================================================
-- MOTOLOGIC GARAGE — TAHAP 3: SKEMA DATABASE & KEBIJAKAN RLS SUPABASE
-- Jalankan skrip ini di Supabase SQL Editor (aman dijalankan ulang / idempoten).
-- Tidak merusak atau mengubah struktur tabel Workshop yang sudah ada.
-- ============================================================================

-- 1. Helper normalisasi plat nomor (menghilangkan spasi/simbol & uppercase)
CREATE OR REPLACE FUNCTION public.normalize_plate_number(raw_plate text)
RETURNS text
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT upper(regexp_replace(coalesce(raw_plate, ''), '[^A-Za-z0-9]', '', 'g'));
$$;

-- ============================================================================
-- 2. TABEL KHUSUS PENGENDARA (GARAGE)
-- ============================================================================

-- 2a. garage_vehicles: Daftar motor milik masing-masing pengguna
CREATE TABLE IF NOT EXISTS public.garage_vehicles (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    brand text NOT NULL,
    model text NOT NULL,
    plate_number text NOT NULL,
    body_type text NOT NULL CHECK (
        body_type IN ('MATIC_COMPACT', 'MATIC_MAXI', 'UNDERBONE', 'SPORT', 'TRAIL')
    ),
    odometer_km integer NOT NULL DEFAULT 0 CHECK (odometer_km >= 0),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_garage_vehicles_user_id
    ON public.garage_vehicles (user_id, created_at);

CREATE INDEX IF NOT EXISTS idx_garage_vehicles_plate_norm
    ON public.garage_vehicles (public.normalize_plate_number(plate_number));

-- 2b. garage_components: Komponen & interval kesehatan per motor
CREATE TABLE IF NOT EXISTS public.garage_components (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id uuid NOT NULL REFERENCES public.garage_vehicles(id) ON DELETE CASCADE,
    name text NOT NULL,
    category text NOT NULL DEFAULT 'umum',
    last_service_km integer NOT NULL DEFAULT 0 CHECK (last_service_km >= 0),
    interval_km integer NOT NULL CHECK (interval_km > 0),
    interval_months integer NOT NULL CHECK (interval_months > 0),
    last_service_date timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_garage_components_vehicle_id
    ON public.garage_components (vehicle_id);

-- 2c. garage_service_records: Buku servis digital (manual & hasil sinkron nota bengkel)
CREATE TABLE IF NOT EXISTS public.garage_service_records (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id uuid NOT NULL REFERENCES public.garage_vehicles(id) ON DELETE CASCADE,
    service_date timestamptz NOT NULL DEFAULT now(),
    odometer_km integer NOT NULL DEFAULT 0 CHECK (odometer_km >= 0),
    title text NOT NULL,
    workshop_name text NOT NULL DEFAULT 'Catat Mandiri',
    cost bigint NOT NULL DEFAULT 0 CHECK (cost >= 0),
    notes text NOT NULL DEFAULT '',
    source text NOT NULL DEFAULT 'MANUAL' CHECK (source IN ('MANUAL', 'WORKSHOP_SYNC')),
    external_transaction_id uuid NULL
);

CREATE INDEX IF NOT EXISTS idx_garage_service_records_vehicle_date
    ON public.garage_service_records (vehicle_id, service_date DESC);

-- Cegah duplikasi saat sinkronisasi ulang transaksi bengkel yang sama
CREATE UNIQUE INDEX IF NOT EXISTS uq_garage_service_records_vehicle_ext_tx
    ON public.garage_service_records (vehicle_id, external_transaction_id)
    WHERE external_transaction_id IS NOT NULL;

-- ============================================================================
-- 3. ROW LEVEL SECURITY (RLS) UNTUK TABEL GARAGE
-- ============================================================================

ALTER TABLE public.garage_vehicles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.garage_components ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.garage_service_records ENABLE ROW LEVEL SECURITY;

-- --- garage_vehicles ---
DROP POLICY IF EXISTS "garage_vehicles_select_own" ON public.garage_vehicles;
CREATE POLICY "garage_vehicles_select_own"
    ON public.garage_vehicles
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "garage_vehicles_insert_own" ON public.garage_vehicles;
CREATE POLICY "garage_vehicles_insert_own"
    ON public.garage_vehicles
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "garage_vehicles_update_own" ON public.garage_vehicles;
CREATE POLICY "garage_vehicles_update_own"
    ON public.garage_vehicles
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "garage_vehicles_delete_own" ON public.garage_vehicles;
CREATE POLICY "garage_vehicles_delete_own"
    ON public.garage_vehicles
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- --- garage_components ---
DROP POLICY IF EXISTS "garage_components_select_own" ON public.garage_components;
CREATE POLICY "garage_components_select_own"
    ON public.garage_components
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_components.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_components_insert_own" ON public.garage_components;
CREATE POLICY "garage_components_insert_own"
    ON public.garage_components
    FOR INSERT
    TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_components.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_components_update_own" ON public.garage_components;
CREATE POLICY "garage_components_update_own"
    ON public.garage_components
    FOR UPDATE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_components.vehicle_id
              AND v.user_id = auth.uid()
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_components.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_components_delete_own" ON public.garage_components;
CREATE POLICY "garage_components_delete_own"
    ON public.garage_components
    FOR DELETE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_components.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

-- --- garage_service_records ---
DROP POLICY IF EXISTS "garage_service_records_select_own" ON public.garage_service_records;
CREATE POLICY "garage_service_records_select_own"
    ON public.garage_service_records
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_service_records.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_service_records_insert_own" ON public.garage_service_records;
CREATE POLICY "garage_service_records_insert_own"
    ON public.garage_service_records
    FOR INSERT
    TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_service_records.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_service_records_update_own" ON public.garage_service_records;
CREATE POLICY "garage_service_records_update_own"
    ON public.garage_service_records
    FOR UPDATE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_service_records.vehicle_id
              AND v.user_id = auth.uid()
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_service_records.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "garage_service_records_delete_own" ON public.garage_service_records;
CREATE POLICY "garage_service_records_delete_own"
    ON public.garage_service_records
    FOR DELETE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.garage_vehicles v
            WHERE v.id = garage_service_records.vehicle_id
              AND v.user_id = auth.uid()
        )
    );

-- ============================================================================
-- 4. INTEGRASI AMAN DENGAN TABEL MOTOLOGIC WORKSHOP
--    (workshops, work_orders, transactions, transaction_items)
-- ============================================================================

-- Pastikan kolom address tersedia pada workshops (non-destruktif)
ALTER TABLE public.workshops
    ADD COLUMN IF NOT EXISTS address text;

-- 4a. Policy baca daftar bengkel mitra (hanya untuk pengguna terautentikasi)
--     Aplikasi klien hanya mengambil kolom publik: id, name, address.
DROP POLICY IF EXISTS "garage_workshops_select_authenticated" ON public.workshops;
CREATE POLICY "garage_workshops_select_authenticated"
    ON public.workshops
    FOR SELECT
    TO authenticated
    USING (true);

-- RPC ringan & aman untuk daftar bengkel publik + jumlah antrean aktif
-- tanpa membuka detail work_orders milik pelanggan lain.
CREATE OR REPLACE FUNCTION public.get_public_workshops()
RETURNS TABLE (
    id uuid,
    name text,
    address text,
    active_queue_count bigint
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT
        w.id,
        coalesce(nullif(trim(w.name), ''), 'Bengkel Mitra MotoLogic') AS name,
        coalesce(nullif(trim(w.address), ''), 'Alamat bengkel belum dilengkapi') AS address,
        count(wo.id) FILTER (WHERE wo.status IN ('queued', 'in_progress')) AS active_queue_count
    FROM public.workshops w
    LEFT JOIN public.work_orders wo ON wo.workshop_id = w.id
    GROUP BY w.id, w.name, w.address
    ORDER BY w.name ASC;
$$;

REVOKE ALL ON FUNCTION public.get_public_workshops() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_public_workshops() TO authenticated;

-- 4b. Policy booking antrean di public.work_orders untuk pengendara
--     Struktur tabel Workshop: id, workshop_id, nopol, customer_name, whatsapp,
--     complaint, status, mechanic_id, notes, transaction_id, created_by, created_at
DROP POLICY IF EXISTS "garage_work_orders_insert_booking" ON public.work_orders;
CREATE POLICY "garage_work_orders_insert_booking"
    ON public.work_orders
    FOR INSERT
    TO authenticated
    WITH CHECK (
        status = 'queued'
        AND mechanic_id IS NULL
        AND transaction_id IS NULL
        AND (created_by IS NULL OR created_by = auth.uid())
        AND EXISTS (
            SELECT 1
            FROM public.workshops w
            WHERE w.id = work_orders.workshop_id
        )
    );

DROP POLICY IF EXISTS "garage_work_orders_select_own" ON public.work_orders;
CREATE POLICY "garage_work_orders_select_own"
    ON public.work_orders
    FOR SELECT
    TO authenticated
    USING (created_by = auth.uid());

DROP POLICY IF EXISTS "garage_work_orders_cancel_own" ON public.work_orders;
CREATE POLICY "garage_work_orders_cancel_own"
    ON public.work_orders
    FOR UPDATE
    TO authenticated
    USING (
        created_by = auth.uid()
        AND status = 'queued'
    )
    WITH CHECK (
        created_by = auth.uid()
        AND status = 'cancelled'
    );

-- 4c. Policy baca nota transaksi selesai milik plat nomor motor user sendiri
--     (untuk fitur "Sinkronkan Nota Bengkel" di Tab 2 Riwayat)
DROP POLICY IF EXISTS "garage_transactions_select_by_own_plate" ON public.transactions;
CREATE POLICY "garage_transactions_select_by_own_plate"
    ON public.transactions
    FOR SELECT
    TO authenticated
    USING (
        status = 'completed'
        AND public.normalize_plate_number(nopol) <> ''
        AND EXISTS (
            SELECT 1
            FROM public.garage_vehicles gv
            WHERE gv.user_id = auth.uid()
              AND public.normalize_plate_number(gv.plate_number) = public.normalize_plate_number(transactions.nopol)
        )
    );

DROP POLICY IF EXISTS "garage_transaction_items_select_by_own_plate" ON public.transaction_items;
CREATE POLICY "garage_transaction_items_select_by_own_plate"
    ON public.transaction_items
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.transactions t
            JOIN public.garage_vehicles gv
              ON gv.user_id = auth.uid()
             AND public.normalize_plate_number(gv.plate_number) = public.normalize_plate_number(t.nopol)
            WHERE t.id = transaction_items.transaction_id
              AND t.status = 'completed'
              AND public.normalize_plate_number(t.nopol) <> ''
        )
    );
