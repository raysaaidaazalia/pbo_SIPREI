--
-- PostgreSQL database dump
--

\restrict YeEwhnVQJHpG95VRIqqP0Ku4KpZhwUdxi6vXtbGfcnfcId8pM6dlg5lncL6MqgQ

-- Dumped from database version 17.11
-- Dumped by pg_dump version 17.12

-- Started on 2026-12-09 19:47:04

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
-- TOC entry 3659 (class 0 OID 0)
-- Dependencies: 4
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON SCHEMA public IS 'standard public schema';


--
-- TOC entry 926 (class 1247 OID 18397)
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
-- TOC entry 902 (class 1247 OID 18100)
-- Name: metode_pembayaran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.metode_pembayaran_enum AS ENUM (
    'TRANSFER_BCA',
    'TRANSFER_BRI',
    'TRANSFER_BSI',
    'TRANSFER_MANDIRI'
);


--
-- TOC entry 899 (class 1247 OID 18092)
-- Name: metode_pengiriman_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.metode_pengiriman_enum AS ENUM (
    'INSTANT_GOJEK',
    'EKSPEDISI_JNE',
    'EKSPEDISI_JNT'
);


--
-- TOC entry 887 (class 1247 OID 18052)
-- Name: role_user; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.role_user AS ENUM (
    'CUSTOMER',
    'ADMIN'
);


--
-- TOC entry 923 (class 1247 OID 18327)
-- Name: status_pelunasan_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.status_pelunasan_enum AS ENUM (
    'BELUM_LUNAS',
    'LUNAS'
);


--
-- TOC entry 896 (class 1247 OID 18084)
-- Name: status_pembayaran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.status_pembayaran_enum AS ENUM (
    'MENUNGGU_VERIFIKASI',
    'TERVERIFIKASI',
    'DITOLAK'
);


--
-- TOC entry 893 (class 1247 OID 18070)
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
-- TOC entry 890 (class 1247 OID 18064)
-- Name: tipe_ukuran_enum; Type: TYPE; Schema: public; Owner: -
--

CREATE TYPE public.tipe_ukuran_enum AS ENUM (
    'STANDAR',
    'CUSTOM'
);


--
-- TOC entry 268 (class 1255 OID 19445)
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


--
-- TOC entry 269 (class 1255 OID 20110)
-- Name: validasi_status_pesanan(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.validasi_status_pesanan() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF OLD.status_pesanan::text IN ('SELESAI', 'DIBATALKAN') THEN
        RAISE EXCEPTION 'Pesanan % sudah berstatus final (%) dan tidak dapat diubah.',
            OLD.id_pesanan, OLD.status_pesanan;
    END IF;

    IF NEW.status_pesanan::text IN ('DIPROSES', 'DIKIRIM', 'SELESAI')
       AND NOT EXISTS (
            SELECT 1 FROM public.pembayaran b
            WHERE b.id_pesanan = NEW.id_pesanan
              AND b.status_pembayaran::text = 'TERVERIFIKASI'
       ) THEN
        RAISE EXCEPTION 'Pesanan % belum memiliki pembayaran terverifikasi.', NEW.id_pesanan;
    END IF;

    RETURN NEW;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 256 (class 1259 OID 20130)
-- Name: batas_reset_password_ip; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.batas_reset_password_ip (
    kunci character varying(64) NOT NULL,
    mulai timestamp with time zone DEFAULT now() NOT NULL,
    jumlah integer NOT NULL,
    CONSTRAINT batas_reset_password_ip_jumlah_check CHECK ((jumlah >= 0))
);


--
-- TOC entry 238 (class 1259 OID 18179)
-- Name: detail_pesanan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detail_pesanan (
    id_detail integer NOT NULL,
    id_pesanan integer NOT NULL,
    id_produk integer NOT NULL,
    tipe_ukuran public.tipe_ukuran_enum NOT NULL,
    jumlah integer NOT NULL,
    harga_satuan numeric(12,0),
    panjang integer NOT NULL,
    lebar integer NOT NULL,
    tinggi integer,
    catatan_pesanan text,
    jumlah_set_tambahan integer DEFAULT 0 NOT NULL,
    CONSTRAINT detail_pesanan_harga_satuan_check CHECK ((harga_satuan >= (0)::numeric)),
    CONSTRAINT detail_pesanan_jumlah_check CHECK ((jumlah > 0)),
    CONSTRAINT detail_pesanan_lebar_check CHECK ((lebar > 0)),
    CONSTRAINT detail_pesanan_panjang_check CHECK ((panjang > 0)),
    CONSTRAINT detail_pesanan_set_tambahan_check CHECK ((jumlah_set_tambahan >= 0)),
    CONSTRAINT detail_pesanan_tinggi_positive_or_null CHECK (((tinggi IS NULL) OR (tinggi > 0)))
);


--
-- TOC entry 3660 (class 0 OID 0)
-- Dependencies: 238
-- Name: COLUMN detail_pesanan.harga_satuan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.harga_satuan IS 'Harga final per unit yang ditetapkan admin; NULL sebelum verifikasi harga';


--
-- TOC entry 3661 (class 0 OID 0)
-- Dependencies: 238
-- Name: COLUMN detail_pesanan.panjang; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.panjang IS 'Snapshot panjang pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 3662 (class 0 OID 0)
-- Dependencies: 238
-- Name: COLUMN detail_pesanan.lebar; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.lebar IS 'Snapshot lebar pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 3663 (class 0 OID 0)
-- Dependencies: 238
-- Name: COLUMN detail_pesanan.tinggi; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.detail_pesanan.tinggi IS 'Snapshot tinggi pesanan: ukuran standar produk atau ukuran custom dari customer';


--
-- TOC entry 237 (class 1259 OID 18178)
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
-- TOC entry 3664 (class 0 OID 0)
-- Dependencies: 237
-- Name: detail_pesanan_id_detail_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.detail_pesanan_id_detail_seq OWNED BY public.detail_pesanan.id_detail;


--
-- TOC entry 246 (class 1259 OID 19476)
-- Name: detail_pesanan_tambahan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detail_pesanan_tambahan (
    id_detail integer NOT NULL,
    jenis_sarung character varying(10) NOT NULL,
    panjang integer NOT NULL,
    lebar integer NOT NULL,
    CONSTRAINT detail_pesanan_tambahan_check CHECK (((panjang IS NULL) = (lebar IS NULL))),
    CONSTRAINT detail_pesanan_tambahan_jenis_sarung_check CHECK (((jenis_sarung)::text = ANY ((ARRAY['BANTAL'::character varying, 'GULING'::character varying])::text[]))),
    CONSTRAINT detail_pesanan_tambahan_lebar_check CHECK ((lebar > 0)),
    CONSTRAINT detail_pesanan_tambahan_panjang_check CHECK ((panjang > 0))
);


--
-- TOC entry 239 (class 1259 OID 18309)
-- Name: keranjang_pelanggan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.keranjang_pelanggan (
    id_user integer NOT NULL,
    item_id character varying(32) NOT NULL,
    item_data text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT keranjang_pelanggan_item_id_check CHECK (((item_id)::text ~ '^[a-f0-9]{32}$'::text))
);


--
-- TOC entry 240 (class 1259 OID 18488)
-- Name: password_reset_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.password_reset_state (
    id_user integer NOT NULL,
    password_reset_otp_digest character varying(64),
    password_reset_otp_expires_at timestamp with time zone,
    password_reset_attempt_count smallint DEFAULT 0 NOT NULL,
    password_reset_last_sent_at timestamp with time zone,
    password_reset_flow_digest character varying(64),
    password_reset_verified_at timestamp with time zone,
    password_reset_grant_digest character varying(64),
    password_reset_grant_expires_at timestamp with time zone,
    password_reset_request_count integer DEFAULT 0 NOT NULL,
    password_reset_request_window_started_at timestamp with time zone,
    id_password_reset bigint NOT NULL
);


--
-- TOC entry 241 (class 1259 OID 18595)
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
-- TOC entry 236 (class 1259 OID 18161)
-- Name: pembayaran; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pembayaran (
    id_pembayaran integer NOT NULL,
    id_pesanan integer NOT NULL,
    metode_pembayaran public.metode_pembayaran_enum NOT NULL,
    nominal_transfer numeric(12,0) NOT NULL,
    bukti_transfer character varying(255) NOT NULL,
    status_pembayaran public.status_pembayaran_enum DEFAULT 'MENUNGGU_VERIFIKASI'::public.status_pembayaran_enum NOT NULL,
    tanggal_upload timestamp with time zone DEFAULT now() NOT NULL,
    tanggal_verifikasi timestamp with time zone,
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
-- TOC entry 235 (class 1259 OID 18160)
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
-- TOC entry 3665 (class 0 OID 0)
-- Dependencies: 235
-- Name: pembayaran_id_pembayaran_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.pembayaran_id_pembayaran_seq OWNED BY public.pembayaran.id_pembayaran;


--
-- TOC entry 255 (class 1259 OID 20123)
-- Name: percobaan_login; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.percobaan_login (
    peran character varying(20) NOT NULL,
    kunci character varying(64) NOT NULL,
    jumlah integer DEFAULT 0 NOT NULL,
    kedaluwarsa_pada timestamp with time zone NOT NULL,
    CONSTRAINT percobaan_login_jumlah_check CHECK ((jumlah >= 0))
);


--
-- TOC entry 234 (class 1259 OID 18138)
-- Name: pesanan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pesanan (
    id_pesanan integer NOT NULL,
    id_user integer NOT NULL,
    no_invoice character varying(40),
    tanggal_pesan timestamp with time zone DEFAULT now() NOT NULL,
    status_pesanan public.status_pesanan_enum DEFAULT 'MENUNGGU_VERIFIKASI'::public.status_pesanan_enum NOT NULL,
    tanggal_verifikasi_admin timestamp with time zone,
    alamat_pengiriman text NOT NULL,
    catatan_alamat text,
    metode_pengiriman public.metode_pengiriman_enum NOT NULL,
    catatan_pengiriman text,
    nomor_resi character varying(50),
    diskon numeric(12,0) DEFAULT 0 NOT NULL,
    ongkir numeric(12,0) DEFAULT 0 NOT NULL,
    nomor_telepon_kurir character varying(20),
    CONSTRAINT pesanan_diskon_check CHECK ((diskon >= (0)::numeric)),
    CONSTRAINT pesanan_no_invoice_format CHECK (((no_invoice)::text ~ '^INV-[0-9]{8}(-(SP|BC|SPBC|SB|SG|SBG)-[0-9]+)?-[0-9]{4,}$'::text)),
    CONSTRAINT pesanan_ongkir_check CHECK ((ongkir >= (0)::numeric)),
    CONSTRAINT pesanan_pelacakan_sesuai_metode CHECK ((((metode_pengiriman = 'INSTANT_GOJEK'::public.metode_pengiriman_enum) AND (nomor_resi IS NULL)) OR ((metode_pengiriman <> 'INSTANT_GOJEK'::public.metode_pengiriman_enum) AND (nomor_telepon_kurir IS NULL)))),
    CONSTRAINT pesanan_pelacakan_wajib_saat_dikirim CHECK (((status_pesanan <> ALL (ARRAY['DIKIRIM'::public.status_pesanan_enum, 'SELESAI'::public.status_pesanan_enum])) OR (COALESCE(NULLIF(btrim((nomor_resi)::text), ''::text), NULLIF(btrim((nomor_telepon_kurir)::text), ''::text)) IS NOT NULL))),
    CONSTRAINT pesanan_verifikasi_setelah_pesan CHECK (((tanggal_verifikasi_admin IS NULL) OR (tanggal_verifikasi_admin >= tanggal_pesan)))
);


--
-- TOC entry 254 (class 1259 OID 20112)
-- Name: pesanan_dilihat; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pesanan_dilihat (
    id_pesanan integer NOT NULL,
    tanda character varying(200) NOT NULL,
    dilihat_pada timestamp with time zone DEFAULT now() NOT NULL
);


--
-- TOC entry 233 (class 1259 OID 18137)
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
-- TOC entry 3666 (class 0 OID 0)
-- Dependencies: 233
-- Name: pesanan_id_pesanan_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.pesanan_id_pesanan_seq OWNED BY public.pesanan.id_pesanan;


--
-- TOC entry 232 (class 1259 OID 18122)
-- Name: produk; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.produk (
    id_produk integer NOT NULL,
    nama_produk character varying(150) NOT NULL,
    tinggi_standar integer,
    deskripsi text,
    gambar_produk character varying(255) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    jenis_kain public.jenis_kain_enum,
    motif character varying(150),
    tambahan_set_sarung_harga numeric(12,0) DEFAULT 0 NOT NULL,
    jumlah_terjual bigint DEFAULT 0 NOT NULL,
    harga_set_sarung numeric(12,0),
    CONSTRAINT produk_gambar_format_storage CHECK (((gambar_produk)::text ~~ 'supabase://%'::text)),
    CONSTRAINT produk_harga_set_sarung_check CHECK ((harga_set_sarung > (0)::numeric)),
    CONSTRAINT produk_jumlah_terjual_check CHECK ((jumlah_terjual >= 0)),
    CONSTRAINT produk_tambahan_set_sarung_harga_nonnegative CHECK ((tambahan_set_sarung_harga >= (0)::numeric)),
    CONSTRAINT produk_tinggi_standar_positive_or_null CHECK (((tinggi_standar IS NULL) OR (tinggi_standar > 0)))
);


--
-- TOC entry 231 (class 1259 OID 18121)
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
-- TOC entry 3667 (class 0 OID 0)
-- Dependencies: 231
-- Name: produk_id_produk_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.produk_id_produk_seq OWNED BY public.produk.id_produk;


--
-- TOC entry 247 (class 1259 OID 19502)
-- Name: produk_ukuran_sarung; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.produk_ukuran_sarung (
    id_produk integer NOT NULL,
    jenis_sarung character varying(10) NOT NULL,
    panjang integer NOT NULL,
    lebar integer NOT NULL,
    CONSTRAINT produk_ukuran_sarung_jenis_sarung_check CHECK (((jenis_sarung)::text = ANY ((ARRAY['BANTAL'::character varying, 'GULING'::character varying])::text[]))),
    CONSTRAINT produk_ukuran_sarung_lebar_check CHECK ((lebar > 0)),
    CONSTRAINT produk_ukuran_sarung_panjang_check CHECK ((panjang > 0))
);


--
-- TOC entry 245 (class 1259 OID 19364)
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
    harga numeric(12,0) NOT NULL,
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
-- TOC entry 244 (class 1259 OID 19363)
-- Name: produk_variasi_id_variasi_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.produk_variasi_id_variasi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 3668 (class 0 OID 0)
-- Dependencies: 244
-- Name: produk_variasi_id_variasi_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.produk_variasi_id_variasi_seq OWNED BY public.produk_variasi.id_variasi;


--
-- TOC entry 243 (class 1259 OID 18995)
-- Name: remember_me_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.remember_me_tokens (
    id_token bigint NOT NULL,
    id_user integer NOT NULL,
    selector character varying(32) NOT NULL,
    validator_hash character varying(64) NOT NULL,
    credential_fingerprint character varying(64) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    last_used_at timestamp with time zone,
    CONSTRAINT remember_me_tokens_credential_fingerprint_check CHECK (((credential_fingerprint)::text ~ '^[a-f0-9]{64}$'::text)),
    CONSTRAINT remember_me_tokens_selector_check CHECK (((selector)::text ~ '^[a-f0-9]{32}$'::text)),
    CONSTRAINT remember_me_tokens_validator_hash_check CHECK (((validator_hash)::text ~ '^[a-f0-9]{64}$'::text))
);


--
-- TOC entry 242 (class 1259 OID 18994)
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
-- TOC entry 230 (class 1259 OID 18110)
-- Name: user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public."user" (
    id_user integer NOT NULL,
    nama character varying(100) NOT NULL,
    email character varying(150) NOT NULL,
    password character varying(255) NOT NULL,
    no_hp character varying(20) NOT NULL,
    role public.role_user NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    alamat_pengiriman text
);


--
-- TOC entry 229 (class 1259 OID 18109)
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
-- TOC entry 3669 (class 0 OID 0)
-- Dependencies: 229
-- Name: user_id_user_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_id_user_seq OWNED BY public."user".id_user;


--
-- TOC entry 248 (class 1259 OID 20080)
-- Name: v_detail_pesanan; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_detail_pesanan AS
 SELECT d.id_detail,
    d.id_pesanan,
    d.id_produk,
    d.tipe_ukuran,
    d.jumlah,
    d.harga_satuan,
    d.panjang,
    d.lebar,
    d.tinggi,
    d.catatan_pesanan,
    d.jumlah_set_tambahan AS tambah_sarban,
    d.jumlah_set_tambahan AS tambah_sargul,
    b.panjang AS panjang_sarung_bantal,
    b.lebar AS lebar_sarung_bantal,
    g.panjang AS panjang_sarung_guling,
    g.lebar AS lebar_sarung_guling,
    d.jumlah_set_tambahan
   FROM ((public.detail_pesanan d
     LEFT JOIN public.detail_pesanan_tambahan b ON (((b.id_detail = d.id_detail) AND ((b.jenis_sarung)::text = 'BANTAL'::text))))
     LEFT JOIN public.detail_pesanan_tambahan g ON (((g.id_detail = d.id_detail) AND ((g.jenis_sarung)::text = 'GULING'::text))));


--
-- TOC entry 250 (class 1259 OID 20090)
-- Name: v_penawaran_produk; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_penawaran_produk AS
 SELECT id_produk,
    kategori_jual,
    harga_jual,
    panjang_kasur,
    lebar_kasur
   FROM (( SELECT DISTINCT ON (v.id_produk, v.jenis_variasi) v.id_produk,
                CASE v.jenis_variasi
                    WHEN 'PAKET'::text THEN 'SPREI_BED_COVER'::character varying
                    ELSE v.jenis_variasi
                END AS kategori_jual,
            v.harga AS harga_jual,
            v.panjang_kasur,
            v.lebar_kasur
           FROM public.produk_variasi v
          WHERE ((v.jenis_variasi)::text = ANY ((ARRAY['SPREI'::character varying, 'BED_COVER'::character varying, 'PAKET'::character varying])::text[]))
          ORDER BY v.id_produk, v.jenis_variasi, v.harga, v.panjang_kasur, v.lebar_kasur)
        UNION ALL
         SELECT p.id_produk,
            'SARUNG_BANTAL_GULING'::character varying,
            p.harga_set_sarung,
            NULL::integer AS int4,
            NULL::integer AS int4
           FROM public.produk p
          WHERE (p.harga_set_sarung IS NOT NULL)) o;


--
-- TOC entry 249 (class 1259 OID 20085)
-- Name: v_pesanan_total; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_pesanan_total AS
SELECT
    NULL::integer AS id_pesanan,
    NULL::numeric AS subtotal,
    NULL::numeric AS tagihan_terverifikasi,
    NULL::numeric AS total;


--
-- TOC entry 252 (class 1259 OID 20099)
-- Name: v_produk; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_produk AS
 SELECT p.id_produk,
    p.nama_produk,
    p.tinggi_standar,
    p.deskripsi,
    p.gambar_produk,
    p.created_at,
    p.jenis_kain,
    p.motif,
    p.tambahan_set_sarung_harga,
    p.jumlah_terjual,
    p.harga_set_sarung,
    sb.panjang AS panjang_sarung_bantal_standar,
    sb.lebar AS lebar_sarung_bantal_standar,
    sg.panjang AS panjang_sarung_guling_standar,
    sg.lebar AS lebar_sarung_guling_standar
   FROM ((public.produk p
     LEFT JOIN public.produk_ukuran_sarung sb ON (((sb.id_produk = p.id_produk) AND ((sb.jenis_sarung)::text = 'BANTAL'::text))))
     LEFT JOIN public.produk_ukuran_sarung sg ON (((sg.id_produk = p.id_produk) AND ((sg.jenis_sarung)::text = 'GULING'::text))));


--
-- TOC entry 251 (class 1259 OID 20095)
-- Name: v_produk_kategori_utama; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_produk_kategori_utama AS
 SELECT DISTINCT ON (id_produk) id_produk,
    kategori_jual AS kategori_utama
   FROM public.v_penawaran_produk
  ORDER BY id_produk,
        CASE kategori_jual
            WHEN 'SPREI'::text THEN 1
            WHEN 'BED_COVER'::text THEN 2
            WHEN 'SPREI_BED_COVER'::text THEN 3
            ELSE 4
        END;


--
-- TOC entry 253 (class 1259 OID 20104)
-- Name: view_laporan_penjualan; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.view_laporan_penjualan AS
 SELECT p.id_pesanan,
    COALESCE(p.no_invoice, (('ORD-'::text || p.id_pesanan))::character varying) AS kode,
    p.tanggal_pesan,
    (p.status_pesanan)::text AS status_pesanan,
    u.nama AS nama_pelanggan,
    u.no_hp AS telepon,
    t.total,
    COALESCE(detail.daftar_produk, 'Produk tidak tersedia'::text) AS daftar_produk,
    COALESCE(detail.daftar_spesifikasi, 'Spesifikasi tidak tersedia'::text) AS daftar_spesifikasi,
    (bayar.status_pembayaran)::text AS status_pembayaran,
    (bayar.metode_pembayaran)::text AS metode_pembayaran,
    bayar.nominal_transfer,
    bayar.bukti_transfer,
    bayar.catatan_admin
   FROM ((((public.pesanan p
     JOIN public.v_pesanan_total t ON ((t.id_pesanan = p.id_pesanan)))
     JOIN public."user" u ON ((u.id_user = p.id_user)))
     LEFT JOIN ( SELECT d.id_pesanan,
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
           FROM (public.v_detail_pesanan d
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
-- TOC entry 3391 (class 2604 OID 18182)
-- Name: detail_pesanan id_detail; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan ALTER COLUMN id_detail SET DEFAULT nextval('public.detail_pesanan_id_detail_seq'::regclass);


--
-- TOC entry 3388 (class 2604 OID 18164)
-- Name: pembayaran id_pembayaran; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran ALTER COLUMN id_pembayaran SET DEFAULT nextval('public.pembayaran_id_pembayaran_seq'::regclass);


--
-- TOC entry 3383 (class 2604 OID 18141)
-- Name: pesanan id_pesanan; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan ALTER COLUMN id_pesanan SET DEFAULT nextval('public.pesanan_id_pesanan_seq'::regclass);


--
-- TOC entry 3379 (class 2604 OID 18125)
-- Name: produk id_produk; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk ALTER COLUMN id_produk SET DEFAULT nextval('public.produk_id_produk_seq'::regclass);


--
-- TOC entry 3398 (class 2604 OID 19367)
-- Name: produk_variasi id_variasi; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi ALTER COLUMN id_variasi SET DEFAULT nextval('public.produk_variasi_id_variasi_seq'::regclass);


--
-- TOC entry 3377 (class 2604 OID 18113)
-- Name: user id_user; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user" ALTER COLUMN id_user SET DEFAULT nextval('public.user_id_user_seq'::regclass);


--
-- TOC entry 3489 (class 2606 OID 20136)
-- Name: batas_reset_password_ip batas_reset_password_ip_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.batas_reset_password_ip
    ADD CONSTRAINT batas_reset_password_ip_pkey PRIMARY KEY (kunci);


--
-- TOC entry 3461 (class 2606 OID 18195)
-- Name: detail_pesanan detail_pesanan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_pkey PRIMARY KEY (id_detail);


--
-- TOC entry 3481 (class 2606 OID 19487)
-- Name: detail_pesanan_tambahan detail_pesanan_tambahan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan_tambahan
    ADD CONSTRAINT detail_pesanan_tambahan_pkey PRIMARY KEY (id_detail, jenis_sarung);


--
-- TOC entry 3465 (class 2606 OID 18318)
-- Name: keranjang_pelanggan keranjang_pelanggan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keranjang_pelanggan
    ADD CONSTRAINT keranjang_pelanggan_pkey PRIMARY KEY (id_user, item_id);


--
-- TOC entry 3467 (class 2606 OID 18597)
-- Name: password_reset_state password_reset_state_id_user_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_id_user_key UNIQUE (id_user);


--
-- TOC entry 3469 (class 2606 OID 18604)
-- Name: password_reset_state password_reset_state_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_pkey PRIMARY KEY (id_password_reset);


--
-- TOC entry 3459 (class 2606 OID 18172)
-- Name: pembayaran pembayaran_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran
    ADD CONSTRAINT pembayaran_pkey PRIMARY KEY (id_pembayaran);


--
-- TOC entry 3487 (class 2606 OID 20129)
-- Name: percobaan_login percobaan_login_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.percobaan_login
    ADD CONSTRAINT percobaan_login_pkey PRIMARY KEY (peran, kunci);


--
-- TOC entry 3485 (class 2606 OID 20117)
-- Name: pesanan_dilihat pesanan_dilihat_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan_dilihat
    ADD CONSTRAINT pesanan_dilihat_pkey PRIMARY KEY (id_pesanan);


--
-- TOC entry 3452 (class 2606 OID 18325)
-- Name: pesanan pesanan_no_invoice_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_no_invoice_key UNIQUE (no_invoice);


--
-- TOC entry 3454 (class 2606 OID 18152)
-- Name: pesanan pesanan_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_pkey PRIMARY KEY (id_pesanan);


--
-- TOC entry 3447 (class 2606 OID 18136)
-- Name: produk produk_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk
    ADD CONSTRAINT produk_pkey PRIMARY KEY (id_produk);


--
-- TOC entry 3483 (class 2606 OID 19509)
-- Name: produk_ukuran_sarung produk_ukuran_sarung_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_ukuran_sarung
    ADD CONSTRAINT produk_ukuran_sarung_pkey PRIMARY KEY (id_produk, jenis_sarung);


--
-- TOC entry 3477 (class 2606 OID 19377)
-- Name: produk_variasi produk_variasi_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_pkey PRIMARY KEY (id_variasi);


--
-- TOC entry 3479 (class 2606 OID 19433)
-- Name: produk_variasi produk_variasi_ukuran_unik; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_ukuran_unik UNIQUE (id_produk, jenis_variasi, panjang_kasur, lebar_kasur);


--
-- TOC entry 3472 (class 2606 OID 19004)
-- Name: remember_me_tokens remember_me_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_pkey PRIMARY KEY (id_token);


--
-- TOC entry 3474 (class 2606 OID 19006)
-- Name: remember_me_tokens remember_me_tokens_selector_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_selector_key UNIQUE (selector);


--
-- TOC entry 3443 (class 2606 OID 18120)
-- Name: user user_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user"
    ADD CONSTRAINT user_email_key UNIQUE (email);


--
-- TOC entry 3445 (class 2606 OID 18118)
-- Name: user user_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public."user"
    ADD CONSTRAINT user_pkey PRIMARY KEY (id_user);


--
-- TOC entry 3462 (class 1259 OID 19452)
-- Name: idx_detail_pesanan_pesanan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detail_pesanan_pesanan ON public.detail_pesanan USING btree (id_pesanan);


--
-- TOC entry 3463 (class 1259 OID 19453)
-- Name: idx_detail_pesanan_produk; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detail_pesanan_produk ON public.detail_pesanan USING btree (id_produk);


--
-- TOC entry 3455 (class 1259 OID 19295)
-- Name: idx_pembayaran_active_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_active_order ON public.pembayaran USING btree (id_pesanan) WHERE (status_pembayaran = ANY (ARRAY['MENUNGGU_VERIFIKASI'::public.status_pembayaran_enum, 'TERVERIFIKASI'::public.status_pembayaran_enum]));


--
-- TOC entry 3456 (class 1259 OID 19970)
-- Name: idx_pembayaran_latest_by_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_latest_by_order ON public.pembayaran USING btree (id_pesanan, tanggal_upload DESC, id_pembayaran DESC) INCLUDE (status_pembayaran, tanggal_verifikasi);


--
-- TOC entry 3457 (class 1259 OID 18339)
-- Name: idx_pembayaran_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pembayaran_status ON public.pembayaran USING btree (status_pembayaran);


--
-- TOC entry 3448 (class 1259 OID 19957)
-- Name: idx_pesanan_auto_cancel_status_date; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_auto_cancel_status_date ON public.pesanan USING btree (tanggal_pesan, id_pesanan) WHERE (status_pesanan = ANY (ARRAY['MENUNGGU_VERIFIKASI'::public.status_pesanan_enum, 'MENUNGGU_PEMBAYARAN'::public.status_pesanan_enum]));


--
-- TOC entry 3449 (class 1259 OID 18337)
-- Name: idx_pesanan_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_status ON public.pesanan USING btree (status_pesanan);


--
-- TOC entry 3450 (class 1259 OID 19454)
-- Name: idx_pesanan_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pesanan_user ON public.pesanan USING btree (id_user);


--
-- TOC entry 3475 (class 1259 OID 19385)
-- Name: produk_variasi_id_produk_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX produk_variasi_id_produk_idx ON public.produk_variasi USING btree (id_produk);


--
-- TOC entry 3470 (class 1259 OID 19012)
-- Name: remember_me_tokens_expires_at_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX remember_me_tokens_expires_at_idx ON public.remember_me_tokens USING btree (expires_at);


--
-- TOC entry 3649 (class 2618 OID 20088)
-- Name: v_pesanan_total _RETURN; Type: RULE; Schema: public; Owner: -
--

CREATE OR REPLACE VIEW public.v_pesanan_total AS
 SELECT p.id_pesanan,
    COALESCE(sum(((d.jumlah)::numeric * d.harga_satuan)), (0)::numeric) AS subtotal,
        CASE
            WHEN ((p.tanggal_verifikasi_admin IS NOT NULL) AND (p.status_pesanan <> 'MENUNGGU_VERIFIKASI'::public.status_pesanan_enum)) THEN sum(((d.jumlah)::numeric * d.harga_satuan))
            ELSE NULL::numeric
        END AS tagihan_terverifikasi,
    ((COALESCE(sum(((d.jumlah)::numeric * d.harga_satuan)), (0)::numeric) + p.ongkir) - p.diskon) AS total
   FROM (public.pesanan p
     LEFT JOIN public.detail_pesanan d ON ((d.id_pesanan = p.id_pesanan)))
  GROUP BY p.id_pesanan;


--
-- TOC entry 3501 (class 2620 OID 19446)
-- Name: pesanan trg_update_produk_jumlah_terjual; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_update_produk_jumlah_terjual AFTER UPDATE OF status_pesanan ON public.pesanan FOR EACH ROW WHEN ((old.status_pesanan IS DISTINCT FROM new.status_pesanan)) EXECUTE FUNCTION public.sync_product_sales_count_from_order_status();


--
-- TOC entry 3502 (class 2620 OID 20111)
-- Name: pesanan trg_validasi_status_pesanan; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_validasi_status_pesanan BEFORE UPDATE OF status_pesanan ON public.pesanan FOR EACH ROW WHEN ((old.status_pesanan IS DISTINCT FROM new.status_pesanan)) EXECUTE FUNCTION public.validasi_status_pesanan();


--
-- TOC entry 3492 (class 2606 OID 18196)
-- Name: detail_pesanan detail_pesanan_id_pesanan_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_id_pesanan_fkey FOREIGN KEY (id_pesanan) REFERENCES public.pesanan(id_pesanan) ON DELETE CASCADE;


--
-- TOC entry 3493 (class 2606 OID 18201)
-- Name: detail_pesanan detail_pesanan_id_produk_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan
    ADD CONSTRAINT detail_pesanan_id_produk_fkey FOREIGN KEY (id_produk) REFERENCES public.produk(id_produk) ON DELETE RESTRICT;


--
-- TOC entry 3498 (class 2606 OID 19488)
-- Name: detail_pesanan_tambahan detail_pesanan_tambahan_id_detail_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detail_pesanan_tambahan
    ADD CONSTRAINT detail_pesanan_tambahan_id_detail_fkey FOREIGN KEY (id_detail) REFERENCES public.detail_pesanan(id_detail) ON DELETE CASCADE;


--
-- TOC entry 3494 (class 2606 OID 18319)
-- Name: keranjang_pelanggan keranjang_pelanggan_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keranjang_pelanggan
    ADD CONSTRAINT keranjang_pelanggan_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


--
-- TOC entry 3495 (class 2606 OID 18495)
-- Name: password_reset_state password_reset_state_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_state
    ADD CONSTRAINT password_reset_state_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


--
-- TOC entry 3491 (class 2606 OID 18173)
-- Name: pembayaran pembayaran_id_pesanan_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pembayaran
    ADD CONSTRAINT pembayaran_id_pesanan_fkey FOREIGN KEY (id_pesanan) REFERENCES public.pesanan(id_pesanan) ON DELETE RESTRICT;


--
-- TOC entry 3500 (class 2606 OID 20118)
-- Name: pesanan_dilihat pesanan_dilihat_id_pesanan_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan_dilihat
    ADD CONSTRAINT pesanan_dilihat_id_pesanan_fkey FOREIGN KEY (id_pesanan) REFERENCES public.pesanan(id_pesanan) ON DELETE CASCADE;


--
-- TOC entry 3490 (class 2606 OID 18155)
-- Name: pesanan pesanan_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pesanan
    ADD CONSTRAINT pesanan_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE RESTRICT;


--
-- TOC entry 3499 (class 2606 OID 19510)
-- Name: produk_ukuran_sarung produk_ukuran_sarung_id_produk_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_ukuran_sarung
    ADD CONSTRAINT produk_ukuran_sarung_id_produk_fkey FOREIGN KEY (id_produk) REFERENCES public.produk(id_produk) ON DELETE CASCADE;


--
-- TOC entry 3497 (class 2606 OID 19380)
-- Name: produk_variasi produk_variasi_id_produk_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.produk_variasi
    ADD CONSTRAINT produk_variasi_id_produk_fkey FOREIGN KEY (id_produk) REFERENCES public.produk(id_produk) ON DELETE CASCADE;


--
-- TOC entry 3496 (class 2606 OID 19007)
-- Name: remember_me_tokens remember_me_tokens_id_user_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.remember_me_tokens
    ADD CONSTRAINT remember_me_tokens_id_user_fkey FOREIGN KEY (id_user) REFERENCES public."user"(id_user) ON DELETE CASCADE;


-- Completed on 2026-12-09 19:47:14

--
-- PostgreSQL database dump complete
--

\unrestrict YeEwhnVQJHpG95VRIqqP0Ku4KpZhwUdxi6vXtbGfcnfcId8pM6dlg5lncL6MqgQ

