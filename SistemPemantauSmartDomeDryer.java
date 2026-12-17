import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/*
 * Sistem Pemantau Smart Dome Dryer - UAP PBO
 *
 * Satu file Java saja. Tanpa Maven, tanpa JavaFX, tanpa library luar.
 * Jalankan dari terminal di folder file ini:
 *
 *     java SistemPemantauSmartDomeDryer.java
 *
 * Tampilannya sederhana saja. Konsep di dalamnya:
 * - Petani hanya MEMANTAU dan mengatur exhaust (AUTO / ON / OFF).
 * - Petani TIDAK memasukkan data suhu, kelembapan, atau kadar air.
 * - Karena sensor IoT belum ada datanya, semua data berasal dari
 *   data dummy yang mengalir sendiri secara real time:
 *   suhu, kelembapan, hujan/cuaca, dan status alat terhubung.
 * - Kadar air dan prakiraan hari siap angkut dihitung dengan rumus
 *   model di class ModelKadarAir, bukan diketik oleh user.
 * - 1 pembaruan tiap 2 detik mewakili 1 jam pengeringan
 *   (simulasi dipercepat supaya perubahan terlihat saat presentasi).
 */

// ============================================================
// Pertemuan 13 dan 14: GUI dan Event Handling
// Tampilan dashboard sederhana memakai Java Swing bawaan JDK.
// ============================================================
public class SistemPemantauSmartDomeDryer extends JFrame {
    private static final Color KREM = new Color(0xFD, 0xFB, 0xF7);
    private static final Color COKELAT = new Color(0x5C, 0x3A, 0x21);
    private static final Color GARIS = new Color(0xDE, 0xD6, 0xCC);
    private static final Color HIJAU = new Color(0x15, 0x80, 0x3D);
    private static final Color MERAH = new Color(0xB9, 0x1C, 0x1C);
    private static final Color TEKS = new Color(0x4F, 0x4A, 0x45);

    // Data dan alat yang dipantau.
    private DataDummyService dataDummy;
    private SesiPengeringan sesi;
    private ExhaustFan exhaust1;
    private ExhaustFan exhaust2;
    private String modeExhaust; // AUTO, ON, atau OFF
    private int jamKe;

    // Komponen tampilan yang berubah tiap data dummy baru.
    private JLabel labelCuaca;
    private JLabel labelPembaruan;
    private JLabel nilaiSuhu;
    private JLabel nilaiKelembapan;
    private JLabel nilaiKadar;
    private JLabel keteranganKadar;
    private JLabel nilaiPrakiraan;
    private JLabel keteranganPrakiraan;
    private JLabel statusExhaust1;
    private JLabel statusExhaust2;
    private JButton tombolAuto;
    private JButton tombolOn;
    private JButton tombolOff;
    private DefaultTableModel modelTabel;
    private JTable tabelRiwayat;

    public SistemPemantauSmartDomeDryer() {
        super("Sistem Pemantau Smart Dome Dryer");
        dataDummy = new DataDummyService();
        sesi = new SesiPengeringan(ModelKadarAir.KADAR_AWAL, ModelKadarAir.TARGET_KADAR);
        exhaust1 = new ExhaustFan("Exhaust 1");
        exhaust2 = new ExhaustFan("Exhaust 2");
        modeExhaust = "AUTO";
        jamKe = 0;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 650);
        setLocationRelativeTo(null);
        getContentPane().setBackground(KREM);

        JPanel utama = new JPanel(new BorderLayout(0, 12));
        utama.setBackground(KREM);
        utama.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        add(utama);

        utama.add(buatBagianAtas(), BorderLayout.NORTH);
        utama.add(buatTabelRiwayat(), BorderLayout.CENTER);

        JLabel catatan = new JLabel(
                "Data dummy real time, 1 pembaruan = 1 jam pengeringan (simulasi dipercepat). "
                        + "Kadar air dan prakiraan dihitung dengan rumus model.");
        catatan.setFont(new Font("SansSerif", Font.PLAIN, 12));
        catatan.setForeground(TEKS);
        utama.add(catatan, BorderLayout.SOUTH);

        // Riwayat awal 12 jam supaya dashboard langsung terisi.
        for (int i = 0; i < 12; i++) {
            tambahDataDummy();
        }

        // Data dummy baru tiap 2 detik, tanpa user menginput apa pun.
        Timer timer = new Timer(2000, e -> tambahDataDummy());
        timer.start();
    }

    // Judul, baris status, empat kotak statistik, dan kontrol exhaust.
    private JPanel buatBagianAtas() {
        JPanel atas = new JPanel(new BorderLayout(0, 10));
        atas.setBackground(KREM);

        JPanel judulPanel = new JPanel(new BorderLayout(0, 2));
        judulPanel.setBackground(KREM);
        JLabel judul = new JLabel("Sistem Pemantau Smart Dome Dryer");
        judul.setFont(new Font("SansSerif", Font.BOLD, 24));
        judul.setForeground(COKELAT);
        judulPanel.add(judul, BorderLayout.NORTH);
        JLabel subjudul = new JLabel("Sistem Pengering Biji Kopi");
        subjudul.setFont(new Font("SansSerif", Font.PLAIN, 14));
        subjudul.setForeground(TEKS);
        judulPanel.add(subjudul, BorderLayout.CENTER);

        // Baris status kecil: alat, cuaca, dan pembaruan terakhir.
        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        statusPanel.setBackground(KREM);
        JLabel labelAlat = new JLabel("Alat Terhubung (mode data dummy)");
        labelAlat.setFont(new Font("SansSerif", Font.BOLD, 13));
        labelAlat.setForeground(HIJAU);
        labelCuaca = new JLabel("Cuaca Saat Ini: Tidak hujan");
        labelCuaca.setFont(new Font("SansSerif", Font.PLAIN, 13));
        labelCuaca.setForeground(TEKS);
        labelPembaruan = new JLabel("Pembaruan terakhir: -");
        labelPembaruan.setFont(new Font("SansSerif", Font.PLAIN, 13));
        labelPembaruan.setForeground(TEKS);
        statusPanel.add(labelAlat);
        statusPanel.add(labelCuaca);
        statusPanel.add(labelPembaruan);
        judulPanel.add(statusPanel, BorderLayout.SOUTH);
        atas.add(judulPanel, BorderLayout.NORTH);

        // Empat kotak statistik sederhana berjajar.
        JPanel statistik = new JPanel(new GridLayout(1, 4, 10, 0));
        statistik.setBackground(KREM);
        nilaiSuhu = new JLabel("-", SwingConstants.CENTER);
        nilaiKelembapan = new JLabel("-", SwingConstants.CENTER);
        nilaiKadar = new JLabel("-", SwingConstants.CENTER);
        keteranganKadar = new JLabel("Target siap angkut: 16%", SwingConstants.CENTER);
        nilaiPrakiraan = new JLabel("-", SwingConstants.CENTER);
        keteranganPrakiraan = new JLabel("-", SwingConstants.CENTER);
        statistik.add(buatKotakStatistik("Suhu Dome", nilaiSuhu,
                new JLabel("Suhu ruang pengeringan", SwingConstants.CENTER)));
        statistik.add(buatKotakStatistik("Kelembapan Udara", nilaiKelembapan,
                new JLabel("Kelembapan di dalam dome", SwingConstants.CENTER)));
        statistik.add(buatKotakStatistik("Kadar Air Kopi", nilaiKadar, keteranganKadar));
        statistik.add(buatKotakStatistik("Prakiraan Siap Angkut", nilaiPrakiraan, keteranganPrakiraan));
        atas.add(statistik, BorderLayout.CENTER);

        // Status exhaust dan tombol AUTO / ON / OFF.
        JPanel exhaustPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 6));
        exhaustPanel.setBackground(Color.WHITE);
        exhaustPanel.setBorder(BorderFactory.createLineBorder(GARIS));
        JLabel judulExhaust = new JLabel("Kipas Pembuang Udara:");
        judulExhaust.setFont(new Font("SansSerif", Font.BOLD, 14));
        judulExhaust.setForeground(COKELAT);
        statusExhaust1 = new JLabel("Exhaust 1: -");
        statusExhaust2 = new JLabel("Exhaust 2: -");
        statusExhaust1.setFont(new Font("SansSerif", Font.BOLD, 14));
        statusExhaust2.setFont(new Font("SansSerif", Font.BOLD, 14));
        tombolAuto = new JButton("AUTO");
        tombolOn = new JButton("ON");
        tombolOff = new JButton("OFF");
        tombolAuto.addActionListener(e -> ubahModeExhaust("AUTO"));
        tombolOn.addActionListener(e -> ubahModeExhaust("ON"));
        tombolOff.addActionListener(e -> ubahModeExhaust("OFF"));
        exhaustPanel.add(judulExhaust);
        exhaustPanel.add(statusExhaust1);
        exhaustPanel.add(statusExhaust2);
        exhaustPanel.add(tombolAuto);
        exhaustPanel.add(tombolOn);
        exhaustPanel.add(tombolOff);
        atas.add(exhaustPanel, BorderLayout.SOUTH);

        return atas;
    }

    private JPanel buatKotakStatistik(String judul, JLabel nilai, JLabel keterangan) {
        JPanel kotak = new JPanel(new BorderLayout(0, 4));
        kotak.setBackground(Color.WHITE);
        kotak.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GARIS),
                BorderFactory.createEmptyBorder(10, 8, 10, 8)));
        JLabel labelJudul = new JLabel(judul, SwingConstants.CENTER);
        labelJudul.setFont(new Font("SansSerif", Font.BOLD, 13));
        labelJudul.setForeground(COKELAT);
        nilai.setFont(new Font("SansSerif", Font.BOLD, 22));
        nilai.setForeground(COKELAT);
        keterangan.setFont(new Font("SansSerif", Font.PLAIN, 11));
        keterangan.setForeground(TEKS);
        kotak.add(labelJudul, BorderLayout.NORTH);
        kotak.add(nilai, BorderLayout.CENTER);
        kotak.add(keterangan, BorderLayout.SOUTH);
        return kotak;
    }

    // Tabel riwayat pembacaan, bertambah tiap data dummy baru.
    private JScrollPane buatTabelRiwayat() {
        String[] kolom = {"Jam ke", "Suhu Dome", "Kelembapan", "Cuaca",
                "Kadar Air", "Exhaust 1", "Exhaust 2"};
        modelTabel = new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int baris, int kolom) {
                return false;
            }
        };
        tabelRiwayat = new JTable(modelTabel);
        tabelRiwayat.setFont(new Font("SansSerif", Font.PLAIN, 13));
        tabelRiwayat.setRowHeight(22);
        tabelRiwayat.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 13));
        JScrollPane gulir = new JScrollPane(tabelRiwayat);
        gulir.setBorder(BorderFactory.createLineBorder(GARIS));
        return gulir;
    }

    // Satu langkah data dummy: baca sensor dummy, hitung kadar dengan
    // rumus, atur exhaust, lalu segarkan tampilan dan tabel.
    private void tambahDataDummy() {
        try {
            jamKe++;
            PembacaanSensor pembacaan = dataDummy.buatPembacaan(jamKe);

            double kadarBaru = ModelKadarAir.langkahModel(
                    sesi.getKadarSekarang(), pembacaan.getSuhu(),
                    pembacaan.getKelembapan(), 1.0);
            pembacaan.setKadarAir(kadarBaru);

            aturExhaust(pembacaan.getKelembapan());
            pembacaan.setExhaust1Menyala(exhaust1.isMenyala());
            pembacaan.setExhaust2Menyala(exhaust2.isMenyala());
            sesi.tambahPembacaan(pembacaan);

            segarkanTampilan(pembacaan);
            modelTabel.addRow(new Object[]{
                    pembacaan.getJamKe(),
                    String.format(Locale.US, "%.1f C", pembacaan.getSuhu()),
                    String.format(Locale.US, "%.1f%%", pembacaan.getKelembapan()),
                    pembacaan.isHujan() ? "Hujan" : "Tidak hujan",
                    String.format(Locale.US, "%.1f%%", pembacaan.getKadarAir()),
                    pembacaan.isExhaust1Menyala() ? "MENYALA" : "MATI",
                    pembacaan.isExhaust2Menyala() ? "MENYALA" : "MATI"
            });
            int barisTerakhir = modelTabel.getRowCount() - 1;
            tabelRiwayat.scrollRectToVisible(tabelRiwayat.getCellRect(barisTerakhir, 0, true));
        } catch (SensorTidakValidException e) {
            // Data dummy tidak valid dilewati saja, dashboard tetap jalan.
            System.out.println("Pembacaan dilewati: " + e.getMessage());
        }
    }

    // AUTO: exhaust menyala saat kelembapan 70% atau lebih.
    // ON: paksa keduanya menyala. OFF: paksa keduanya mati.
    private void aturExhaust(double kelembapan) {
        boolean menyala;
        if (modeExhaust.equals("ON")) {
            menyala = true;
        } else if (modeExhaust.equals("OFF")) {
            menyala = false;
        } else {
            menyala = kelembapan >= 70.0;
        }
        if (menyala) {
            exhaust1.nyalakan();
            exhaust2.nyalakan();
        } else {
            exhaust1.matikan();
            exhaust2.matikan();
        }
    }

    // Tombol AUTO / ON / OFF hanya mengatur kipas exhaust.
    private void ubahModeExhaust(String modeBaru) {
        modeExhaust = modeBaru;
        PembacaanSensor terakhir = sesi.getPembacaanTerakhir();
        if (terakhir != null) {
            aturExhaust(terakhir.getKelembapan());
            segarkanStatusExhaust();
        }
    }

    private void segarkanTampilan(PembacaanSensor pembacaan) {
        labelCuaca.setText("Cuaca Saat Ini: " + (pembacaan.isHujan() ? "Hujan" : "Tidak hujan"));
        labelPembaruan.setText("Pembaruan terakhir: pukul "
                + LocalTime.now().format(DateTimeFormatter.ofPattern("HH.mm.ss")));
        nilaiSuhu.setText(String.format(Locale.US, "%.1f C", pembacaan.getSuhu()));
        nilaiKelembapan.setText(String.format(Locale.US, "%.1f%%", pembacaan.getKelembapan()));
        nilaiKadar.setText(String.format(Locale.US, "%.1f%%", pembacaan.getKadarAir()));
        int keyakinan = (int) Math.round(ModelKadarAir.confidence(sesi.getJamBerjalan()) * 100.0);
        keteranganKadar.setText("Target 16% | Keyakinan model: " + keyakinan + "%");
        segarkanPrakiraan();
        segarkanStatusExhaust();
    }

    private void segarkanPrakiraan() {
        // Rata-rata suhu dan kelembapan dari 24 pembacaan terakhir.
        ArrayList<PembacaanSensor> riwayat = sesi.getRiwayat();
        int mulai = Math.max(0, riwayat.size() - 24);
        double totalSuhu = 0.0;
        double totalKelembapan = 0.0;
        for (int i = mulai; i < riwayat.size(); i++) {
            totalSuhu += riwayat.get(i).getSuhu();
            totalKelembapan += riwayat.get(i).getKelembapan();
        }
        int jumlah = riwayat.size() - mulai;
        double estimasiJam = ModelKadarAir.estimasiJamSampaiTarget(
                sesi.getKadarSekarang(), totalSuhu / jumlah, totalKelembapan / jumlah);

        if (estimasiJam < 0) {
            nilaiPrakiraan.setFont(new Font("SansSerif", Font.BOLD, 15));
            nilaiPrakiraan.setText("Belum Bisa Diprediksi");
            keteranganPrakiraan.setText("Kelembapan udara terlalu tinggi");
        } else if (estimasiJam == 0) {
            nilaiPrakiraan.setFont(new Font("SansSerif", Font.BOLD, 20));
            nilaiPrakiraan.setText("Siap Diangkut");
            keteranganPrakiraan.setText("Kadar air sudah mencapai 16%");
        } else {
            double hari = estimasiJam / 24.0;
            nilaiPrakiraan.setFont(new Font("SansSerif", Font.BOLD, 22));
            nilaiPrakiraan.setText(String.format(Locale.US, "%.1f hari lagi", hari));
            LocalDate tanggal = LocalDate.now().plusDays(Math.round(hari));
            keteranganPrakiraan.setText("Perkiraan: "
                    + tanggal.format(DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("id", "ID"))));
        }
    }

    private void segarkanStatusExhaust() {
        statusExhaust1.setText("Exhaust 1: " + (exhaust1.isMenyala() ? "MENYALA" : "MATI"));
        statusExhaust1.setForeground(exhaust1.isMenyala() ? HIJAU : MERAH);
        statusExhaust2.setText("Exhaust 2: " + (exhaust2.isMenyala() ? "MENYALA" : "MATI"));
        statusExhaust2.setForeground(exhaust2.isMenyala() ? HIJAU : MERAH);
        tandaiTombol(tombolAuto, modeExhaust.equals("AUTO"));
        tandaiTombol(tombolOn, modeExhaust.equals("ON"));
        tandaiTombol(tombolOff, modeExhaust.equals("OFF"));
    }

    private void tandaiTombol(JButton tombol, boolean terpilih) {
        tombol.setBackground(terpilih ? COKELAT : Color.WHITE);
        tombol.setForeground(terpilih ? Color.WHITE : COKELAT);
        tombol.setFocusPainted(false);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SistemPemantauSmartDomeDryer().setVisible(true));
    }
}

// ============================================================
// Pertemuan 9: Exception Handling
// Exception khusus kalau data sensor dummy tidak masuk akal.
// ============================================================
class SensorTidakValidException extends Exception {
    public SensorTidakValidException(String pesan) {
        super(pesan);
    }
}

// ============================================================
// Pertemuan 7: Abstract Class
// Sensor adalah class abstrak, tidak bisa dibuat objeknya langsung.
// ============================================================
abstract class Sensor {
    // Pertemuan 4: Encapsulation, field private + getter/setter.
    private String id;
    private String nama;

    public Sensor(String id, String nama) {
        this.id = id;
        this.nama = nama;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNama() {
        return nama;
    }

    public void setNama(String nama) {
        this.nama = nama;
    }

    // Abstract method, wajib di-override subclass (Pertemuan 5 dan 7).
    public abstract String bacaStatus();
}

// ============================================================
// Pertemuan 3 dan 5: Class, Object, Inheritance
// SensorSuhuKelembapan mewarisi Sensor dengan kata kunci extends.
// ============================================================
class SensorSuhuKelembapan extends Sensor {
    private double suhu;
    private double kelembapan;

    public SensorSuhuKelembapan(String id, String nama) {
        super(id, nama); // memanggil constructor superclass
    }

    public double getSuhu() {
        return suhu;
    }

    public void setSuhu(double suhu) {
        this.suhu = suhu;
    }

    public double getKelembapan() {
        return kelembapan;
    }

    public void setKelembapan(double kelembapan) {
        this.kelembapan = kelembapan;
    }

    @Override
    public String bacaStatus() {
        return String.format(Locale.US, "Suhu %.1f C, kelembapan %.1f%%", suhu, kelembapan);
    }
}

// Sensor hujan dummy. Cuaca di header berasal dari sensor ini,
// bukan dari API cuaca.
class SensorHujan extends Sensor {
    private boolean hujan;

    public SensorHujan(String id, String nama) {
        super(id, nama);
    }

    public boolean isHujan() {
        return hujan;
    }

    public void setHujan(boolean hujan) {
        this.hujan = hujan;
    }

    @Override
    public String bacaStatus() {
        return hujan ? "Hujan" : "Tidak hujan";
    }
}

// ============================================================
// Pertemuan 7: Interface
// Semua alat yang bisa dikendalikan wajib punya method ini.
// ============================================================
interface DapatDikendalikan {
    void nyalakan();

    void matikan();

    boolean isMenyala();
}

// Kipas exhaust. Implementasi interface memakai kata kunci implements.
class ExhaustFan implements DapatDikendalikan {
    private String nama;
    private boolean menyala;

    public ExhaustFan(String nama) {
        this.nama = nama;
        this.menyala = false;
    }

    public String getNama() {
        return nama;
    }

    public void setNama(String nama) {
        this.nama = nama;
    }

    @Override
    public void nyalakan() {
        menyala = true;
    }

    @Override
    public void matikan() {
        menyala = false;
    }

    @Override
    public boolean isMenyala() {
        return menyala;
    }
}

// ============================================================
// Pertemuan 3: Class dan Object
// Satu pembacaan sensor pada satu jam pengeringan.
// ============================================================
class PembacaanSensor {
    private int jamKe;
    private double suhu;
    private double kelembapan;
    private boolean hujan;
    private boolean terhubung;
    private double kadarAir;
    private boolean exhaust1Menyala;
    private boolean exhaust2Menyala;

    public PembacaanSensor(int jamKe, double suhu, double kelembapan,
                           boolean hujan, boolean terhubung)
            throws SensorTidakValidException {
        // Validasi data. Kalau tidak valid, lempar exception.
        if (suhu < -10 || suhu > 80) {
            throw new SensorTidakValidException("Suhu tidak valid: " + suhu);
        }
        if (kelembapan < 0 || kelembapan > 100) {
            throw new SensorTidakValidException("Kelembapan tidak valid: " + kelembapan);
        }
        this.jamKe = jamKe;
        this.suhu = suhu;
        this.kelembapan = kelembapan;
        this.hujan = hujan;
        this.terhubung = terhubung;
    }

    public int getJamKe() {
        return jamKe;
    }

    public double getSuhu() {
        return suhu;
    }

    public double getKelembapan() {
        return kelembapan;
    }

    public boolean isHujan() {
        return hujan;
    }

    public boolean isTerhubung() {
        return terhubung;
    }

    public double getKadarAir() {
        return kadarAir;
    }

    public void setKadarAir(double kadarAir) {
        this.kadarAir = kadarAir;
    }

    public boolean isExhaust1Menyala() {
        return exhaust1Menyala;
    }

    public void setExhaust1Menyala(boolean exhaust1Menyala) {
        this.exhaust1Menyala = exhaust1Menyala;
    }

    public boolean isExhaust2Menyala() {
        return exhaust2Menyala;
    }

    public void setExhaust2Menyala(boolean exhaust2Menyala) {
        this.exhaust2Menyala = exhaust2Menyala;
    }
}

// ============================================================
// Pertemuan 10: Association, Aggregation, Composition
// SesiPengeringan memiliki banyak PembacaanSensor (ArrayList).
// ============================================================
class SesiPengeringan {
    private double kadarAwal;
    private double kadarSekarang;
    private double targetKadar;
    private int jamBerjalan;
    private ArrayList<PembacaanSensor> riwayat;

    public SesiPengeringan(double kadarAwal, double targetKadar) {
        this.kadarAwal = kadarAwal;
        this.kadarSekarang = kadarAwal;
        this.targetKadar = targetKadar;
        this.jamBerjalan = 0;
        this.riwayat = new ArrayList<PembacaanSensor>();
    }

    public void tambahPembacaan(PembacaanSensor pembacaan) {
        riwayat.add(pembacaan);
        jamBerjalan = pembacaan.getJamKe();
        kadarSekarang = pembacaan.getKadarAir();
    }

    public double getKadarAwal() {
        return kadarAwal;
    }

    public double getKadarSekarang() {
        return kadarSekarang;
    }

    public void setKadarSekarang(double kadarSekarang) {
        this.kadarSekarang = kadarSekarang;
    }

    public double getTargetKadar() {
        return targetKadar;
    }

    public int getJamBerjalan() {
        return jamBerjalan;
    }

    public ArrayList<PembacaanSensor> getRiwayat() {
        return riwayat;
    }

    public PembacaanSensor getPembacaanTerakhir() {
        if (riwayat.isEmpty()) {
            return null;
        }
        return riwayat.get(riwayat.size() - 1);
    }
}

// ============================================================
// Rumus model kadar air, sama seperti di web aslinya.
// Kadar air bukan dari sensor langsung, tapi hasil perhitungan
// matematika dari suhu dan kelembapan di dalam dome.
// ============================================================
class ModelKadarAir {
    public static final double TARGET_KADAR = 16.0;
    public static final double KADAR_AWAL = 65.0;

    // Kelembapan keseimbangan: M_eq = clamp(8 + 0,15 * (RH - 30), 8, 20)
    public static double mEqDariRh(double kelembapan) {
        double mEq = 8.0 + 0.15 * (kelembapan - 30.0);
        if (mEq < 8.0) {
            mEq = 8.0;
        }
        if (mEq > 20.0) {
            mEq = 20.0;
        }
        return mEq;
    }

    // Laju pengeringan per jam: k = 0,008 * 2^((suhu - 25) / 12)
    // Suhu naik 12 derajat, laju pengeringan menjadi 2 kali lipat.
    public static double kDariSuhu(double suhu) {
        return 0.008 * Math.pow(2.0, (suhu - 25.0) / 12.0);
    }

    // Langkah model satu jam:
    // kadarBaru = M_eq + (kadarLama - M_eq) * exp(-k * dt)
    // dt dibatasi maksimal 1 jam.
    public static double langkahModel(double kadarLama, double suhu,
                                      double kelembapan, double dtJam) {
        double dt = Math.min(dtJam, 1.0);
        double mEq = mEqDariRh(kelembapan);
        double k = kDariSuhu(suhu);
        return mEq + (kadarLama - mEq) * Math.exp(-k * dt);
    }

    // Estimasi jam sampai kadar mencapai target 16%.
    // Hasil -1 artinya belum bisa diprediksi karena kelembapan
    // terlalu tinggi sehingga M_eq masih di atas target.
    public static double estimasiJamSampaiTarget(double kadarSekarang,
                                                 double suhuRataRata,
                                                 double kelembapanRataRata) {
        if (kadarSekarang <= TARGET_KADAR) {
            return 0.0;
        }
        double mEq = mEqDariRh(kelembapanRataRata);
        if (mEq >= TARGET_KADAR) {
            return -1.0;
        }
        double k = kDariSuhu(suhuRataRata);
        return Math.log((kadarSekarang - mEq) / (TARGET_KADAR - mEq)) / k;
    }

    // Keyakinan model: mulai 50% untuk sesi otomatis, menurun
    // selama jendela 7 hari karena belum ada kalibrasi manual.
    public static double confidence(int jamBerjalan) {
        double hasil = 0.5 * (1.0 - jamBerjalan / (7.0 * 24.0));
        if (hasil < 0.0) {
            hasil = 0.0;
        }
        if (hasil > 0.5) {
            hasil = 0.5;
        }
        return hasil;
    }
}

// ============================================================
// Data dummy pengganti sensor IoT.
// Semua data mengalir dari sini: suhu, kelembapan, hujan/cuaca,
// dan status alat terhubung. Kalau alat terputus sistem tidak
// berjalan, jadi selama demo ini berjalan statusnya terhubung.
// Nanti class ini saja yang diganti data API/ESP32 asli,
// tampilan dan rumusnya tidak perlu berubah.
// ============================================================
class DataDummyService {
    private Random random;
    private SensorSuhuKelembapan sensorSuhuKelembapan;
    private SensorHujan sensorHujan;
    private boolean terhubung;
    private double suhuTerakhir;
    private double kelembapanTerakhir;

    public DataDummyService() {
        random = new Random();
        sensorSuhuKelembapan = new SensorSuhuKelembapan("DHT22-01", "Sensor Suhu dan Kelembapan Dome");
        sensorHujan = new SensorHujan("RAIN-01", "Sensor Hujan");
        terhubung = true;
        suhuTerakhir = 34.0;
        kelembapanTerakhir = 84.0;
    }

    public PembacaanSensor buatPembacaan(int jamKe) throws SensorTidakValidException {
        // Suhu dome bergerak pelan di kisaran 31 sampai 40 derajat.
        suhuTerakhir += (random.nextDouble() - 0.5) * 1.6;
        if (suhuTerakhir < 31.0) {
            suhuTerakhir = 31.0 + random.nextDouble();
        }
        if (suhuTerakhir > 40.0) {
            suhuTerakhir = 40.0 - random.nextDouble();
        }

        // Kelembapan awalnya tinggi, lalu turun pelan selama pengeringan.
        kelembapanTerakhir += (random.nextDouble() - 0.62) * 2.2;
        if (kelembapanTerakhir < 48.0) {
            kelembapanTerakhir = 48.0 + random.nextDouble() * 3.0;
        }
        if (kelembapanTerakhir > 92.0) {
            kelembapanTerakhir = 92.0 - random.nextDouble() * 3.0;
        }

        // Cuaca dari sensor hujan dummy, kadang hujan kadang tidak.
        boolean hujan = random.nextDouble() < 0.12;

        sensorSuhuKelembapan.setSuhu(suhuTerakhir);
        sensorSuhuKelembapan.setKelembapan(kelembapanTerakhir);
        sensorHujan.setHujan(hujan);

        return new PembacaanSensor(jamKe, suhuTerakhir, kelembapanTerakhir, hujan, terhubung);
    }

    public SensorSuhuKelembapan getSensorSuhuKelembapan() {
        return sensorSuhuKelembapan;
    }

    public SensorHujan getSensorHujan() {
        return sensorHujan;
    }

    public boolean isTerhubung() {
        return terhubung;
    }
}
