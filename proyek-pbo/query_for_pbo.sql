--
-- PostgreSQL database dump
--

\restrict HgMJfjjAf0l2yAp2fK25V4dlJ0cdOa89LDycHmfwP7WtzvAhW69ZeOea4k8NbSR

-- Dumped from database version 17.11
-- Dumped by pg_dump version 17.12

-- Started on 2026-12-08 21:55:38

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 4 (class 2615 OID 2200)
-- Name: public; Type: SCHEMA; Schema: -; Owner: -
--

CREATE SCHEMA public;


--
-- TOC entry 3596 (class 0 OID 0)
-- Dependencies: 4
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON SCHEMA public IS 'standard public schema';


--
-- TOC entry 917 (class 1247 OID 18397)
-- Name: jenis_kain_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.jenis_kain_enum AS ENUM (
    'TENCEL',
    'KATUN_JEPANG',
    'KATUN_LOKAL',
    'MICROTENCEL',
    'MICROTEX'
);


--
-- TOC entry 878 (class 1247 OID 18058)
-- Name: kategori_produk_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.kategori_produk_enum AS ENUM (
    'SPREI',
    'BED_COVER',
    'SARUNG_BANTAL_GULING',
    'SPREI_BED_COVER'
);


--
-- TOC entry 893 (class 1247 OID 18100)
-- Name: metode_pembayaran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.metode_pembayaran_enum AS ENUM (
    'TRANSFER_BCA',
    'TRANSFER_BRI',
    'TRANSFER_BSI',
    'TRANSFER_MANDIRI'
);


--
-- TOC entry 890 (class 1247 OID 18092)
-- Name: metode_pengiriman_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.metode_pengiriman_enum AS ENUM (
    'INSTANT_GOJEK',
    'EKSPEDISI_JNE',
    'EKSPEDISI_JNT'
);


--
-- TOC entry 875 (class 1247 OID 18052)
-- Name: role_user; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.role_user AS ENUM (
    'CUSTOMER',
    'ADMIN'
);


--
-- TOC entry 914 (class 1247 OID 18327)
-- Name: status_pelunasan_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.status_pelunasan_enum AS ENUM (
    'BELUM_LUNAS',
    'LUNAS'
);


--
-- TOC entry 887 (class 1247 OID 18084)
-- Name: status_pembayaran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.status_pembayaran_enum AS ENUM (
    'MENUNGGU_VERIFIKASI',
    'TERVERIFIKASI',
    'DITOLAK'
);


--
-- TOC entry 884 (class 1247 OID 18070)
-- Name: status_pesanan_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.status_pesanan_enum AS ENUM (
    'MENUNGGU_VERIFIKASI',
    'MENUNGGU_PEMBAYARAN',
    'DIPROSES',
    'DIKIRIM',
    'SELESAI',
    'DIBATALKAN'
);


--
-- TOC entry 881 (class 1247 OID 18064)
-- Name: tipe_ukuran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.tipe_ukuran_enum AS ENUM (
    'STANDAR',
    'CUSTOM'
);


--
-- TOC entry 256 (class 1255 OID 19297)
-- Name: auto_cancel_expired_orders(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.auto_cancel_expired_orders() RETURNS integer
    LANGUAGE plpgsql
    SET search_path TO 'pg_catalog', 'public'
    AS $$
DECLARE
    v_cancelled_count integer := 0;
BEGIN
    WITH expired_orders AS MATERIALIZED (
        SELECT p.id_pesanan
        FROM public.pesanan AS p
        WHERE p.status_pesanan IN (
            'MENUNGGU_VERIFIKASI'::public.status_pesanan_enum,
            'MENUNGGU_PEMBAYARAN'::public.status_pesanan_enum
        )
          AND CASE
                WHEN p.status_pesanan = 'MENUNGGU_PEMBAYARAN'::public.status_pesanan_enum
                THEN COALESCE(
                    (
                        SELECT CASE
                            WHEN b.status_pembayaran = 'DITOLAK'::public.status_pembayaran_enum
                            THEN b.tanggal_verifikasi
                        END
                        FROM public.pembayaran AS b
                        WHERE b.id_pesanan = p.id_pesanan
                        ORDER BY b.tanggal_upload DESC, b.id_pembayaran DESC
                        LIMIT 1
                    ),
                    p.tanggal_verifikasi_admin,
                    p.tanggal_pesan
                ) + INTERVAL '48 hours'
                ELSE p.tanggal_pesan + INTERVAL '48 hours'
              END <= (clock_timestamp() AT TIME ZONE 'UTC')
          AND NOT EXISTS (
                SELECT 1
                FROM public.pembayaran AS b
                WHERE b.id_pesanan = p.id_pesanan
                  AND b.status_pembayaran IN (
                      'MENUNGGU_VERIFIKASI'::public.status_pembayaran_enum,
                      'TERVERIFIKASI'::public.status_pembayaran_enum
                  )
          )
        ORDER BY p.tanggal_pesan, p.id_pesanan
        FOR UPDATE OF p SKIP LOCKED
    ), cancelled_orders AS (
        UPDATE public.pesanan AS p
        SET status_pesanan = 'DIBATALKAN'::public.status_pesanan_enum
        FROM expired_orders AS expired
        WHERE p.id_pesanan = expired.id_pesanan
          AND p.status_pesanan IN (
              'MENUNGGU_VERIFIKASI'::public.status_pesanan_enum,
              'MENUNGGU_PEMBAYARAN'::public.status_pesanan_enum
          )
        RETURNING p.id_pesanan
    )
    SELECT COUNT(*)::integer
    INTO v_cancelled_count
    FROM cancelled_orders;

    RAISE NOTICE 'Auto-cancel expired orders finished: % order(s) cancelled.', v_cancelled_count;
    RETURN v_cancelled_count;
END;
$$;


--
-- TOC entry 257 (class 1255 OID 19445)
-- Name: sync_product_sales_count_from_order_status(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.sync_product_sales_count_from_order_status() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_was_counted BOOLEAN;
    v_is_counted BOOLEAN;
    v_direction INTEGER;
BEGIN
    v_was_counted := OLD.status_pesanan::text IN ('DIPROSES', 'DIKIRIM', 'SELESAI');
    v_is_counted := NEW.status_pesanan::text IN ('DIPROSES', 'DIKIRIM', 'SELESAI');

    IF v_was_counted = v_is_counted THEN
        RETURN NEW;
    END IF;

    v_direction := CASE WHEN v_is_counted THEN 1 ELSE -1 END;

    UPDATE public.produk AS p
    SET jumlah_terjual = GREATEST(
        0,
        p.jumlah_terjual + (v_direction * detail.total_jumlah)
    )
    FROM (
        SELECT d.id_produk, SUM(d.jumlah)::BIGINT AS total_jumlah
        FROM public.detail_pesanan AS d
        WHERE d.id_pesanan = NEW.id_pesanan
        GROUP BY d.id_produk
    ) AS detail
    WHERE p.id_produk = detail.id_produk;

    RETURN NEW;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 236 (class 1259 OID 18179)
-- Name: detail_pesanan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detail_pesanan (
    id_detail integer NOT NULL,
    id_pesanan integer NOT NULL,
    id_produk integer NOT NULL,
    tipe_ukuran public.tipe_ukuran_enum NOT NULL,
    jumlah integer NOT NULL,
    harga_satuan numeric(12,2),
    panjang integer NOT NULL,
    lebar integer NOT NULL,
    tinggi integer,
    tambah_sarban integer DEFAULT 0 NOT NULL,
    tambah_sargul integer DEFAULT 0 NOT NULL,
    catatan_pesanan text,
    panjang_sarung_bantal integer,
    lebar_sarung_bantal integer,
    panjang_sarung_guling integer,
    lebar_sarung_guling integer,
    CONSTRAINT detail_pesanan_harga_satuan_check CHECK ((harga_satuan >= (0)::numeric)),
    CONSTRAINT detail_pesanan_jumlah_check CHECK ((jumlah > 0)),
    CONSTRAINT detail_pesanan_lebar_check CHECK ((lebar > 0)),
    CONSTRAINT detail_pesanan_panjang_check CHECK ((panjang > 0)),
    CONSTRAINT detail_pesanan_tambah_sarban_check CHECK ((tambah_sarban >= 0)),
    CONSTRAINT detail_pesanan_tambah_sargul_check CHECK ((tambah_sargul >= 0)),
    CONSTRAINT detail_pesanan_tinggi_positive_or_null CHECK (((tinggi IS NULL) OR (tinggi > 0)))
);


--
-- TOC entry 3597 (class 0 OID 0)
-- Dependencies: 236
-- Name: COLUMN detail_pesanan.harga_satuan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.harga_satuan IS 'Harga final per unit yang ditetapkan admin; NULL sebelum verifikasi harga';


--
-- TOC entry 3598 (class 0 OID 0)
-- Dependencies: 236
-- Name: COLUMN detail_pesanan.panjang; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.panjang IS 'Snapshot panjang pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 3599 (class 0 OID 0)
-- Dependencies: 236
-- Name: COLUMN detail_pesanan.lebar; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.lebar IS 'Snapshot lebar pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 3600 (class 0 OID 0)
-- Dependencies: 236
-- Name: COLUMN detail_pesanan.tinggi; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.tinggi IS 'Snapshot tinggi pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 235 (class 1259 OID 18178)
-- Name: detail_pesanan_id_detail_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.detail_pesanan_id_detail_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3601 (class 0 OID 0)
-- Dependencies: 235
-- Name: detail_pesanan_id_detail_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.detail_pesanan_id_detail_seq OWNED BY public.detail_pesanan.id_detail;


--
-- TOC entry 237 (class 1259 OID 18309)
-- Name: keranjang_pelanggan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.keranjang_pelanggan (
    id_user integer NOT NULL,
    item_id character varying(32) NOT NULL,
    item_data text NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    updated_at timestamp without time zone DEFAULT now() NOT NULL,
    CONSTRAINT keranjang_pelanggan_item_id_check CHECK (((item_id)::text ~ '^[a-f0-9]{32}$'::text))
);


--
-- TOC entry 238 (class 1259 OID 18488)
-- Name: password_reset_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.password_reset_state (
    id_user integer NOT NULL,
    password_reset_otp_digest character(64),
    password_reset_otp_expires_at timestamp without time zone,
    password_reset_attempt_count smallint DEFAULT 0 NOT NULL,
    password_reset_last_sent_at timestamp without time zone,
    password_reset_flow_digest character(64),
    password_reset_verified_at timestamp without time zone,
    password_reset_grant_digest character(64),
    password_reset_grant_expires_at timestamp without time zone,
    password_reset_request_count integer DEFAULT 0 NOT NULL,
    password_reset_request_window_started_at timestamp without time zone,
    id_password_reset bigint NOT NULL
);


--
-- TOC entry 239 (class 1259 OID 18595)
-- Name: password_reset_state_id_password_reset_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.password_reset_state ALTER COLUMN id_password_reset ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.password_reset_state_id_password_reset_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 234 (class 1259 OID 18161)
-- Name: pembayaran; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pembayaran (
    id_pembayaran integer NOT NULL,
    id_pesanan integer NOT NULL,
    metode_pembayaran public.metode_pembayaran_enum NOT NULL,
    nominal_transfer numeric(12,2) NOT NULL,
    bukti_transfer character varying(255) NOT NULL,
    status_pembayaran public.status_pembayaran_enum DEFAULT 'MENUNGGU_VERIFIKASI'::public.status_pembayaran_enum NOT NULL,
    tanggal_upload timestamp without time zone DEFAULT now() NOT NULL,
    tanggal_verifikasi timestamp without time zone,
    catatan_admin text,
    bukti_nama_asli character varying(255),
    bukti_ukuran integer,
    bukti_mime character varying(100),
    nama_pemilik_pengirim character varying(100),
    nomor_rekening_pengirim character varying(50),
    CONSTRAINT pembayaran_bukti_ukuran_check CHECK ((bukti_ukuran >= 0)),
    CONSTRAINT pembayaran_nominal_transfer_check CHECK ((nominal_transfer > (0)::numeric))
);


--
-- TOC entry 233 (class 1259 OID 18160)
-- Name: pembayaran_id_pembayaran_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.pembayaran_id_pembayaran_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3602 (class 0 OID 0)
-- Dependencies: 233
-- Name: pembayaran_id_pembayaran_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.pembayaran_id_pembayaran_seq OWNED BY public.pembayaran.id_pembayaran;


--
-- TOC entry 232 (class 1259 OID 18138)
-- Name: pesanan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pesanan (
    id_pesanan integer NOT NULL,
    id_user integer NOT NULL,
    no_invoice character varying(40),
    tanggal_pesan timestamp without time zone DEFAULT now() NOT NULL,
    status_pesanan public.status_pesanan_enum DEFAULT 'MENUNGGU_VERIFIKASI'::public.status_pesanan_enum NOT NULL,
    tanggal_verifikasi_admin timestamp without time zone,
    alamat_pengiriman text NOT NULL,
    catatan_alamat text,
    metode_pengiriman public.metode_pengiriman_enum NOT NULL,
    catatan_pengiriman text,
    nomor_resi character varying(50),
    diskon numeric(12,2) DEFAULT 0 NOT NULL,
    ongkir numeric(12,2) DEFAULT 0 NOT NULL,
    tagihan_pokok numeric(12,2) DEFAULT 0 NOT NULL,
    nomor_telepon_kurir character varying(50),
    CONSTRAINT pesanan_diskon_check CHECK ((diskon >= (0)::numeric)),
    CONSTRAINT pesanan_no_invoice_format CHECK (((no_invoice)::text ~ '^INV-[0-9]{8}(-(SP|BC|SPBC|SB|SG|SBG)-[0-9]+)?-[0-9]{4,}$'::text)),
    CONSTRAINT pesanan_ongkir_check CHECK ((ongkir >= (0)::numeric)),
    CONSTRAINT pesanan_pelacakan_sesuai_metode CHECK ((((metode_pengiriman = 'INSTANT_GOJEK'::public.metode_pengiriman_enum) AND (nomor_resi IS NULL)) OR ((metode_pengiriman <> 'INSTANT_GOJEK'::public.metode_pengiriman_enum) AND (nomor_telepon_kurir IS NULL)))),
    CONSTRAINT pesanan_tagihan_pokok_check CHECK ((tagihan_pokok >= (0)::numeric))
);


--
-- TOC entry 231 (class 1259 OID 18137)
-- Name: pesanan_id_pesanan_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.pesanan_id_pesanan_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3603 (class 0 OID 0)
-- Dependencies: 231
-- Name: pesanan_id_pesanan_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.pesanan_id_pesanan_seq OWNED BY public.pesanan.id_pesanan;


--
-- TOC entry 230 (class 1259 OID 18122)
-- Name: produk; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.produk (
    id_produk integer NOT NULL,
    nama_produk character varying(150) NOT NULL,
    kategori_produk public.kategori_produk_enum NOT NULL,
    tinggi_standar integer,
    harga_dasar numeric(12,2) NOT NULL,
    stok integer DEFAULT 0 NOT NULL,
    deskripsi text,
    gambar_produk character varying(255) NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    jenis_kain public.jenis_kain_enum,
    motif character varying,
    panjang_sarung_bantal_standar integer,
    lebar_sarung_bantal_standar integer,
    panjang_sarung_guling_standar integer,
    lebar_sarung_guling_standar integer,
    tambahan_set_sarung_harga numeric(12,2) DEFAULT 0 NOT NULL,
    jumlah_terjual bigint DEFAULT 0 NOT NULL,
    CONSTRAINT produk_gambar_format_storage CHECK (((gambar_produk)::text ~~ 'supabase://%'::text)),
    CONSTRAINT produk_harga_dasar_check CHECK ((harga_dasar > (0)::numeric)),
    CONSTRAINT produk_jumlah_terjual_check CHECK ((jumlah_terjual >= 0)),
    CONSTRAINT produk_stok_check CHECK ((stok >= 0)),
    CONSTRAINT produk_tambahan_set_sarung_harga_nonnegative CHECK ((tambahan_set_sarung_harga >= (0)::numeric)),
    CONSTRAINT produk_tinggi_standar_positive_or_null CHECK (((tinggi_standar IS NULL) OR (tinggi_standar > 0))),
    CONSTRAINT produk_ukuran_bantal_guling_berpasangan CHECK ((((panjang_sarung_bantal_standar IS NULL) = (lebar_sarung_bantal_standar IS NULL)) AND ((panjang_sarung_guling_standar IS NULL) = (lebar_sarung_guling_standar IS NULL)))),
    CONSTRAINT produk_ukuran_bantal_guling_positif CHECK ((((panjang_sarung_bantal_standar IS NULL) OR (panjang_sarung_bantal_standar > 0)) AND ((lebar_sarung_bantal_standar IS NULL) OR (lebar_sarung_bantal_standar > 0)) AND ((panjang_sarung_guling_standar IS NULL) OR (panjang_sarung_guling_standar > 0)) AND ((lebar_sarung_guling_standar IS NULL) OR (lebar_sarung_guling_standar > 0))))
);


--
-- TOC entry 229 (class 1259 OID 18121)
-- Name: produk_id_produk_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.produk_id_produk_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3604 (class 0 OID 0)
-- Dependencies: 229
-- Name: produk_id_produk_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.produk_id_produk_seq OWNED BY public.produk.id_produk;


--
-- TOC entry 244 (class 1259 OID 19364)
-- Name: produk_variasi; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.produk_variasi (
    id_variasi bigint NOT NULL,
    id_produk integer NOT NULL,
    jenis_variasi character varying(20) NOT NULL,
    panjang_kasur integer NOT NULL,
    lebar_kasur integer NOT NULL,
    panjang_bedcover integer,
    lebar_bedcover integer,
    isi_sarung smallint,
    harga numeric(12,2) NOT NULL,
    CONSTRAINT produk_variasi_harga_check CHECK ((harga > (0)::numeric)),
    CONSTRAINT produk_variasi_isi_sarung_check CHECK ((isi_sarung = ANY (ARRAY[1, 2]))),
    CONSTRAINT produk_variasi_jenis_variasi_check CHECK (((jenis_variasi)::text = ANY ((ARRAY['SPREI'::character varying, 'BED_COVER'::character varying, 'PAKET'::character varying])::text[]))),
    CONSTRAINT produk_variasi_lebar_bedcover_check CHECK ((lebar_bedcover > 0)),
    CONSTRAINT produk_variasi_lebar_kasur_check CHECK ((lebar_kasur > 0)),
    CONSTRAINT produk_variasi_panjang_bedcover_check CHECK ((panjang_bedcover > 0)),
    CONSTRAINT produk_variasi_panjang_kasur_check CHECK ((panjang_kasur > 0)),
    CONSTRAINT produk_variasi_spesifikasi_valid CHECK (((((jenis_variasi)::text = 'SPREI'::text) AND (panjang_bedcover IS NULL) AND (lebar_bedcover IS NULL)) OR (((jenis_variasi)::text = ANY ((ARRAY['BED_COVER'::character varying, 'PAKET'::character varying])::text[])) AND (isi_sarung IS NULL) AND ((panjang_bedcover IS NULL) = (lebar_bedcover IS NULL)))))
);


--
-- TOC entry 243 (class 1259 OID 19363)
-- Name: produk_variasi_id_variasi_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.produk_variasi_id_variasi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3605 (class 0 OID 0)
-- Dependencies: 243
-- Name: produk_variasi_id_variasi_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.produk_variasi_id_variasi_seq OWNED BY public.produk_variasi.id_variasi;


--
-- TOC entry 242 (class 1259 OID 18995)
-- Name: remember_me_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.remember_me_tokens (
    id_token bigint NOT NULL,
    id_user integer,
    role public.role_user NOT NULL,
    account_email character varying(150) NOT NULL,
    account_name character varying(100) NOT NULL,
    selector character varying(32) NOT NULL,
    validator_hash character varying(64) NOT NULL,
    credential_fingerprint character varying(64) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    last_used_at timestamp with time zone,
    CONSTRAINT remember_me_tokens_check CHECK (((id_user IS NOT NULL) OR (role = 'ADMIN'::public.role_user))),
    CONSTRAINT remember_me_tokens_credential_fingerprint_check CHECK (((credential_fingerprint)::text ~ '^[a-f0-9]{64}$'::text)),
    CONSTRAINT remember_me_tokens_selector_check CHECK (((selector)::text ~ '^[a-f0-9]{32}$'::text)),
    CONSTRAINT remember_me_tokens_validator_hash_check CHECK (((validator_hash)::text ~ '^[a-f0-9]{64}$'::text))
);


--
-- TOC entry 241 (class 1259 OID 18994)
-- Name: remember_me_tokens_id_token_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.remember_me_tokens ALTER COLUMN id_token ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.remember_me_tokens_id_token_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 228 (class 1259 OID 18110)
-- Name: user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public."user" (
    id_user integer NOT NULL,
    nama character varying(100) NOT NULL,
    email character varying(150) NOT NULL,
    password character varying(255) NOT NULL,
    no_hp character varying(20) NOT NULL,
    role public.role_user NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    alamat_pengiriman text
);


--
-- TOC entry 227 (class 1259 OID 18109)
-- Name: user_id_user_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_id_user_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3606 (class 0 OID 0)
-- Dependencies: 227
-- Name: user_id_user_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_id_user_seq OWNED BY public."user".id_user;


--
-- TOC entry 240 (class 1259 OID 18611)
-- Name: view_laporan_penjualan; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.view_laporan_penjualan AS
 SELECT p.id_pesanan,
    COALESCE(p.no_invoice, (('ORD-'::text || p.id_pesanan))::character varying) AS kode,
    p.tanggal_pesan,
    (p.status_pesanan)::text AS status_pesanan,
    u.nama AS nama_pelanggan,
    u.no_hp AS telepon,
    ((COALESCE(p.tagihan_pokok, detail.subtotal, (0)::numeric) + p.ongkir) - p.diskon) AS total,
    COALESCE(detail.daftar_produk, 'Produk tidak tersedia'::text) AS daftar_produk,
    COALESCE(detail.daftar_spesifikasi, 'Spesifikasi tidak tersedia'::text) AS daftar_spesifikasi,
    (bayar.status_pembayaran)::text AS status_pembayaran,
    (bayar.metode_pembayaran)::text AS metode_pembayaran,
    bayar.nominal_transfer,
    bayar.bukti_transfer,
    bayar.catatan_admin
   FROM (((public.pesanan p
     JOIN public."user" u ON ((u.id_user = p.id_user)))
     LEFT JOIN ( SELECT d.id_pesanan,
            sum(((d.jumlah)::numeric * COALESCE(d.harga_satuan, pr.harga_dasar))) AS subtotal,
            string_agg((((pr.nama_produk)::text || ' × '::text) || d.jumlah), ', '::text ORDER BY d.id_detail) AS daftar_produk,
            string_agg(((((((((((pr.nama_produk)::text || chr(10)) ||
                CASE (d.tipe_ukuran)::text
                    WHEN 'CUSTOM'::text THEN 'Custom: '::text
                    ELSE 'Standar: '::text
                END) || d.panjang) || ' × '::text) || d.lebar) || ' × '::text) || d.tinggi) || ' cm'::text) ||
                CASE
                    WHEN ((d.tambah_sarban > 0) OR (d.tambah_sargul > 0)) THEN ((((chr(10) || '+ '::text) ||
                    CASE
                        WHEN (d.tambah_sarban > 0) THEN (d.tambah_sarban || ' Sarung Bantal'::text)
                        ELSE ''::text
                    END) ||
                    CASE
                        WHEN ((d.tambah_sarban > 0) AND (d.tambah_sargul > 0)) THEN ', '::text
                        ELSE ''::text
                    END) ||
                    CASE
                        WHEN (d.tambah_sargul > 0) THEN (d.tambah_sargul || ' Sarung Guling'::text)
                        ELSE ''::text
                    END)
                    ELSE ''::text
                END), (chr(10) || chr(10)) ORDER BY d.id_detail) AS daftar_spesifikasi
           FROM (public.detail_pesanan d
             JOIN public.produk pr ON ((pr.id_produk = d.id_produk)))
          GROUP BY d.id_pesanan) detail ON ((detail.id_pesanan = p.id_pesanan)))
     LEFT JOIN LATERAL ( SELECT pembayaran.status_pembayaran,
            pembayaran.metode_pembayaran,
            pembayaran.nominal_transfer,
            pembayaran.bukti_transfer,
            pembayaran.catatan_admin
           FROM public.pembayaran
          WHERE (pembayaran.id_pesanan = p.id_pesanan)
          ORDER BY pembayaran.tanggal_upload DESC, pembayaran.id_pembayaran DESC
         LIMIT 1) bayar ON (true));


--
-- TOC entry 3354 (class 2604 OID 18182)
-- Name: detail_pesanan id_detail; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan ALTER COLUMN id_detail SET DEFAULT nextval('public.detail_pesanan_id_detail_seq'::regclass);


--
-- TOC entry 3351 (class 2604 OID 18164)
-- Name: pembayaran id_pembayaran; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran ALTER COLUMN id_pembayaran SET DEFAULT nextval('public.pembayaran_id_pembayaran_seq'::regclass);


--
-- TOC entry 3345 (class 2604 OID 18141)
-- Name: pesanan id_pesanan; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan ALTER COLUMN id_pesanan SET DEFAULT nextval('public.pesanan_id_pesanan_seq'::regclass);


--
-- TOC entry 3340 (class 2604 OID 18125)
-- Name: produk id_produk; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk ALTER COLUMN id_produk SET DEFAULT nextval('public.produk_id_produk_seq'::regclass);


--
-- TOC entry 3362 (class 2604 OID 19367)
-- Name: produk_variasi id_variasi; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi ALTER COLUMN id_variasi SET DEFAULT nextval('public.produk_variasi_id_variasi_seq'::regclass);


--
-- TOC entry 3338 (class 2604 OID 18113)
-- Name: user id_user; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user" ALTER COLUMN id_user SET DEFAULT nextval('public.user_id_user_seq'::regclass);


--
-- TOC entry 3417 (class 2606 OID 18195)
-- Name: detail_pesanan detail_pesanan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_pkey PRIMARY KEY (id_detail);


--
-- TOC entry 3421 (class 2606 OID 18318)
-- Name: keranjang_pelanggan keranjang_pelanggan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keranjang_pelanggan
    ADD CONSTRAINT keranjang_pelanggan_pkey PRIMARY KEY (id_user, item_id);


--
-- TOC entry 3423 (class 2606 OID 18597)
-- Name: password_reset_state password_reset_state_id_user_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_id_user_key UNIQUE (id_user);


--
-- TOC entry 3425 (class 2606 OID 18604)
-- Name: password_reset_state password_reset_state_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_pkey PRIMARY KEY (id_password_reset);


--
-- TOC entry 3415 (class 2606 OID 18172)
-- Name: pembayaran pembayaran_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran
    ADD CONSTRAINT pembayaran_pkey PRIMARY KEY (id_pembayaran);


--
-- TOC entry 3408 (class 2606 OID 18325)
-- Name: pesanan pesanan_no_invoice_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_no_invoice_key UNIQUE (no_invoice);


--
-- TOC entry 3410 (class 2606 OID 18152)
-- Name: pesanan pesanan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_pkey PRIMARY KEY (id_pesanan);


--
-- TOC entry 3403 (class 2606 OID 18136)
-- Name: produk produk_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk
    ADD CONSTRAINT produk_pkey PRIMARY KEY (id_produk);


--
-- TOC entry 3433 (class 2606 OID 19377)
-- Name: produk_variasi produk_variasi_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_pkey PRIMARY KEY (id_variasi);


--
-- TOC entry 3435 (class 2606 OID 19433)
-- Name: produk_variasi produk_variasi_ukuran_unik; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_ukuran_unik UNIQUE (id_produk, jenis_variasi, panjang_kasur, lebar_kasur);


--
-- TOC entry 3428 (class 2606 OID 19004)
-- Name: remember_me_tokens remember_me_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_pkey PRIMARY KEY (id_token);


--
-- TOC entry 3430 (class 2606 OID 19006)
-- Name: remember_me_tokens remember_me_tokens_selector_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_selector_key UNIQUE (selector);


--
-- TOC entry 3399 (class 2606 OID 18120)
-- Name: user user_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user"
    ADD CONSTRAINT user_email_key UNIQUE (email);


--
-- TOC entry 3401 (class 2606 OID 18118)
-- Name: user user_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user"
    ADD CONSTRAINT user_pkey PRIMARY KEY (id_user);


--
-- TOC entry 3418 (class 1259 OID 19452)
-- Name: idx_detail_pesanan_pesanan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detail_pesanan_pesanan ON public.detail_pesanan USING btree (id_pesanan);


--
-- TOC entry 3419 (class 1259 OID 19453)
-- Name: idx_detail_pesanan_produk; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detail_pesanan_produk ON public.detail_pesanan USING btree (id_produk);


--
-- TOC entry 3411 (class 1259 OID 19295)
-- Name: idx_pembayaran_active_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_active_order ON public.pembayaran USING btree (id_pesanan) WHERE (status_pembayaran = ANY (ARRAY['MENUNGGU_VERIFIKASI'::public.status_pembayaran_enum, 'TERVERIFIKASI'::public.status_pembayaran_enum]));


--
-- TOC entry 3412 (class 1259 OID 19296)
-- Name: idx_pembayaran_latest_by_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_latest_by_order ON public.pembayaran USING btree (id_pesanan, tanggal_upload DESC, id_pembayaran DESC) INCLUDE (status_pembayaran, tanggal_verifikasi);


--
-- TOC entry 3413 (class 1259 OID 18339)
-- Name: idx_pembayaran_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_status ON public.pembayaran USING btree (status_pembayaran);


--
-- TOC entry 3404 (class 1259 OID 19294)
-- Name: idx_pesanan_auto_cancel_status_date; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_auto_cancel_status_date ON public.pesanan USING btree (tanggal_pesan, id_pesanan) WHERE (status_pesanan = ANY (ARRAY['MENUNGGU_VERIFIKASI'::public.status_pesanan_enum, 'MENUNGGU_PEMBAYARAN'::public.status_pesanan_enum]));


--
-- TOC entry 3405 (class 1259 OID 18337)
-- Name: idx_pesanan_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_status ON public.pesanan USING btree (status_pesanan);


--
-- TOC entry 3406 (class 1259 OID 19454)
-- Name: idx_pesanan_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_user ON public.pesanan USING btree (id_user);


--
-- TOC entry 3431 (class 1259 OID 19385)
-- Name: produk_variasi_id_produk_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX produk_variasi_id_produk_idx ON public.produk_variasi USING btree (id_produk);


--
-- TOC entry 3426 (class 1259 OID 19012)
-- Name: remember_me_tokens_expires_at_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX remember_me_tokens_expires_at_idx ON public.remember_me_tokens USING btree (expires_at);


--
-- TOC entry 3444 (class 2620 OID 19446)
-- Name: pesanan trg_update_produk_jumlah_terjual; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_update_produk_jumlah_terjual AFTER UPDATE OF status_pesanan ON public.pesanan FOR EACH ROW WHEN ((old.status_pesanan IS DISTINCT FROM new.status_pesanan)) EXECUTE FUNCTION public.sync_product_sales_count_from_order_status();


--
-- TOC entry 3438 (class 2606 OID 18196)
-- Name: detail_pesanan detail_pesanan_id_pesanan_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_id_pesanan_fkey FOREIGN KEY (id_pesanan) REFERENCES public.pesanan(id_pesanan) ON DELETE CASCADE;


--
-- TOC entry 3439 (class 2606 OID 18201)
-- Name: detail_pesanan detail_pesanan_id_produk_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_id_produk_fkey FOREIGN KEY (id_produk) REFERENCES public.produk(id_produk) ON DELETE RESTRICT;


--
-- TOC entry 3440 (class 2606 OID 18319)
-- Name: keranjang_pelanggan keranjang_pelanggan_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keranjang_pelanggan
    ADD CONSTRAINT keranjang_pelanggan_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


--
-- TOC entry 3441 (class 2606 OID 18495)
-- Name: password_reset_state password_reset_state_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


--
-- TOC entry 3437 (class 2606 OID 18173)
-- Name: pembayaran pembayaran_id_pesanan_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran
    ADD CONSTRAINT pembayaran_id_pesanan_fkey FOREIGN KEY (id_pesanan) REFERENCES public.pesanan(id_pesanan) ON DELETE RESTRICT;


--
-- TOC entry 3436 (class 2606 OID 18155)
-- Name: pesanan pesanan_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE RESTRICT;


--
-- TOC entry 3443 (class 2606 OID 19380)
-- Name: produk_variasi produk_variasi_id_produk_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_id_produk_fkey FOREIGN KEY (id_produk) REFERENCES public.produk(id_produk) ON DELETE CASCADE;


--
-- TOC entry 3442 (class 2606 OID 19007)
-- Name: remember_me_tokens remember_me_tokens_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


-- Completed on 2026-12-08 21:55:50

--
-- PostgreSQL database dump complete
--

\unrestrict HgMJfjjAf0l2yAp2fK25V4dlJ0cdOa89LDycHmfwP7WtzvAhW69ZeOea4k8NbSR

