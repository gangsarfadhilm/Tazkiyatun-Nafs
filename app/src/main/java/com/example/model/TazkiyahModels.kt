package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val dailyGoalCount: Long = 5L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val lastCheckInDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MuhasabahEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val timeWindow: String = TimeWindow.MALAM.name,
    val qalbScore: Long = 3L,
    val detectedAilment: String = HeartAilment.TENANG.name,
    val completedHabits: List<String> = emptyList(),
    val triggerNote: String = "",
    val reframingNote: String = "",
    val gratitudeNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedTimeWindow(): TimeWindow =
        enumValues<TimeWindow>().firstOrNull { it.name == timeWindow } ?: TimeWindow.MALAM

    fun resolvedAilment(): HeartAilment =
        enumValues<HeartAilment>().firstOrNull { it.name == detectedAilment } ?: HeartAilment.TENANG
}

@Keep
@IgnoreExtraProperties
data class SakinahSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val protocolId: String = "",
    val durationSeconds: Long = 0L,
    val cyclesCompleted: Long = 0L,
    val preCalmScore: Long = 3L,
    val postCalmScore: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class TimeWindow(val label: String, val subtitle: String) {
    PAGI("Pagi", "Musyarathah & Niat"),
    SIANG("Siang", "Muraqabah & Jeda"),
    MALAM("Malam", "Muhasabah & Istighfar")
}

enum class HeartAilment(
    val label: String,
    val arabicTerm: String,
    val shortSummary: String,
    val shariaRoot: String,
    val psychologyInsight: String,
    val neuroscienceInsight: String,
    val healingSteps: List<String>
) {
    TENANG(
        label = "Tenang & Terjaga",
        arabicTerm = "قَلْبٌ سَلِيمٌ",
        shortSummary = "Hati berada dalam kondisi stabil, sadar Allah, dan terjaga dari gejolak.",
        shariaRoot = "QS. Asy-Syu'ara [26]: 89 — Yang menyelamatkan di hadapan Allah hanyalah Qalbun Salim (hati yang bersih dan tenteram).",
        psychologyInsight = "Keseimbangan antara penerimaan diri, kejujuran niat (ikhlas), dan regulasi emosi yang matang tanpa penekanan berlebih.",
        neuroscienceInsight = "Korteks prefrontal (PFC) aktif memimpin pengambilan keputusan, sementara aktivitas amigdala dan kadar kortisol berada pada rentang optimal.",
        healingSteps = listOf(
            "Pertahankan dzikir syukur agar sirkuit dopamin-serotonin sehat tetap stabil.",
            "Jaga batas stimulasi digital agar fokus khusyu tidak terpecah.",
            "Bagikan kebaikan kecil kepada sesama untuk memperkuat hormon oksitosin."
        )
    ),
    GHADHAB(
        label = "Amarah (Ghadhab)",
        arabicTerm = "الْغَضَبُ",
        shortSummary = "Ledakan emosi, mudah tersinggung, atau keinginan membalas ketika kehendak terhambat.",
        shariaRoot = "HR. Bukhari: 'Bukanlah orang kuat yang menang bergulat, tetapi yang mampu menahan dirinya saat marah.' Rasulullah menganjurkan ta'awudz, mengubah posisi, dan berwudhu.",
        psychologyInsight = "Amarah sering merupakan emosi sekunder yang menutupi rasa tidak berdaya, kelelahan, atau ego yang terluka.",
        neuroscienceInsight = "Pemicu ancaman memicu 'amygdala hijack' dan lonjakan adrenalin-kortisol selama ~90 detik yang menonaktifkan sementara fungsi rasional korteks prefrontal.",
        healingSteps = listOf(
            "Ucapkan Ta'awudz dan diam selama 90 detik agar gelombang adrenalin alami mereda.",
            "Ubah postur (duduk/berbaring) atau berwudhu dengan air dingin untuk memicu refleks selam saraf vagus.",
            "Lakukan reframing: pisahkan antara perilaku orang lain dan nilai dirimu di sisi Allah."
        )
    ),
    QALAQ(
        label = "Cemas & Gelisah (Qalaq)",
        arabicTerm = "الْقَلَقُ وَالْحُزْنُ",
        shortSummary = "Pikiran berputar mengkhawatirkan masa depan atau penyesalan masa lalu.",
        shariaRoot = "QS. Ar-Ra'd [13]: 28 — 'Ingatlah, hanya dengan mengingat Allah hati menjadi tenteram.' Tawakkal bukan pasif, melainkan menyerahkan hasil setelah ikhtiar.",
        psychologyInsight = "Kecemasan muncul dari ilusi kontrol—keinginan memaksa kepastian atas hal-hal yang di luar kendali manusia.",
        neuroscienceInsight = "Overaktivitas Default Mode Network (DMN) dan sirkuit prediksi ancaman memicu sistem saraf simpatik (fight-or-flight) secara kronis.",
        healingSteps = listOf(
            "Pisahkan secara tertulis: mana ikhtiar dalam kendaliku, dan mana takdir dalam kendali Allah.",
            "Latih napas panjang 4-4-4-4 dengan dzikir 'Hasbunallahu wa ni'mal wakil' untuk mengaktifkan sistem parasimpatik.",
            "Kembali ke momen saat ini (hudhur) dengan merasakan pijakan tubuh saat shalat atau dzikir."
        )
    ),
    HASAD(
        label = "Iri & Dengki (Hasad)",
        arabicTerm = "الْحَسَدُ",
        shortSummary = "Sesak melihat nikmat orang lain atau merasa tertinggal dalam pencapaian duniawi.",
        shariaRoot = "HR. Abu Dawud: 'Jauhilah hasad, karena hasad memakan kebaikan sebagaimana api memakan kayu bakar.' Obatnya adalah mendoakan keberkahan (Barakallahu fih).",
        psychologyInsight = "Hasad lahir dari perbandingan sosial yang memandang rezeki sebagai kue terbatas, sehingga nikmat orang lain terasa mengancam nilai diri.",
        neuroscienceInsight = "Sirkuit perbandingan sosial mengaktifkan korteks cingulate anterior (area nyeri sosial) dan menurunkan kepuasan dopaminergik atas nikmat yang sudah dimiliki.",
        healingSteps = listOf(
            "Segera ucapkan 'Allahumma barik lahu' (Ya Allah berkahilah dia) untuk memutus sirkuit permusuhan.",
            "Kurangi paparan media sosial sementara waktu (puasa perbandingan visual).",
            "Catat 3 nikmat spesifik yang saat ini kamu miliki namun sering terlupakan otak."
        )
    ),
    RIYA(
        label = "Cari Pujian (Riya)",
        arabicTerm = "الرِّيَاءُ",
        shortSummary = "Beramal atau tampil baik demi validasi, pujian, atau takut penilaian manusia.",
        shariaRoot = "HR. Ahmad: Rasulullah mengkhawatirkan syirik kecil (riya) atas umatnya. Imam Al-Ghazali menekankan amal rahasia sebagai terapi utama keikhlasan.",
        psychologyInsight = "Ketergantungan pada validasi eksternal membuat harga diri rapuh dan mudah lelah secara emosional ketika apresiasi tidak datang.",
        neuroscienceInsight = "Otak terjebak dalam 'reward loop' dopamin berbasis validasi sosial (likes/pujian), sehingga motivasi intrinsik melemah.",
        healingSteps = listOf(
            "Miliki minimal satu amal kebaikan rahasia hari ini yang hanya diketahui Allah.",
            "Sebelum bertindak, jeda 5 detik dan tanya: 'Jika tak ada satu pun manusia tahu, apakah aku tetap melakukannya?'",
            "Alihkan kebutuhan pengakuan kepada doa munajat di sepertiga malam atau setelah shalat."
        )
    ),
    KIBR(
        label = "Sombong (Kibr)",
        arabicTerm = "الْكِبْرُ",
        shortSummary = "Merasa lebih benar, sulit menerima nasihat, atau meremehkan orang lain.",
        shariaRoot = "HR. Muslim: 'Sombong adalah menolak kebenaran dan meremehkan manusia.' Tidak akan masuk surga orang yang di hatinya ada seberat biji sawi kesombongan.",
        psychologyInsight = "Kesombongan sering menjadi topeng pertahanan ego terhadap rasa takut terlihat lemah atau tidak sempurna.",
        neuroscienceInsight = "Bias konfirmasi dan aktivasi ego defensif di jaringan prefrontal medial membuat otak menolak koreksi atau masukan baru.",
        healingSteps = listOf(
            "Praktikkan sujud lebih lama dengan menyadari hakikat diri sebagai hamba yang lemah.",
            "Sengaja dengarkan masukan dari orang yang lebih muda atau lebih sederhana tanpa langsung membela diri.",
            "Ucapkan terima kasih dan akui kelebihan orang lain secara tulus hari ini."
        )
    ),
    GHAFLAH(
        label = "Lalai & Hampa (Ghaflah)",
        arabicTerm = "الْغَفْلَةُ",
        shortSummary = "Hati terasa kering, menunda ibadah, tenggelam dalam hiburan tanpa arah.",
        shariaRoot = "QS. Al-Hasyr [59]: 19 — 'Janganlah kamu seperti orang-orang yang lupa kepada Allah, lalu Allah menjadikan mereka lupa kepada diri mereka sendiri.'",
        psychologyInsight = "Ghaflah adalah keterputusan dari makna hidup terdalam yang ditutupi oleh kelelahan mental atau pelarian impulsif.",
        neuroscienceInsight = "Paparan stimulasi cepat (scrolling/hiburan instan) menggeser baseline dopamin, membuat aktivitas bernilai seperti tilawah dan shalat terasa berat.",
        healingSteps = listOf(
            "Lakukan 'Dopamine Reset' ringan: jauhkan gawai 30 menit sebelum tidur dan setelah Subuh.",
            "Mulai dengan target mikro (2 menit istighfar atau 5 ayat Al-Qur'an) agar basal ganglia membentuk ulang kebiasaan.",
            "Ingat kembali tujuan akhir hidup dan doa memohon kelembutan hati."
        )
    )
}

data class NeuroSpiritualHabit(
    val id: String,
    val title: String,
    val shariaBasis: String,
    val neuroBenefit: String
)

val DAILY_HABITS: List<NeuroSpiritualHabit> = listOf(
    NeuroSpiritualHabit(
        id = "SHALAT_KHUSYU",
        title = "Shalat dengan Thuma'ninah",
        shariaBasis = "Menghadirkan hati dan tidak tergesa dalam ruku' & sujud",
        neuroBenefit = "Menggeser gelombang otak ke ritme alfa yang menenangkan"
    ),
    NeuroSpiritualHabit(
        id = "DZIKIR_NAPAS",
        title = "Dzikir & Napas Sadar",
        shariaBasis = "Istighfar, Tasbih, dan doa pagi-petang dengan penghayatan",
        neuroBenefit = "Menstimulasi saraf vagus dan menurunkan hormon kortisol"
    ),
    NeuroSpiritualHabit(
        id = "TILAWAH_TADABBUR",
        title = "Tilawah & Tadabbur Ayat",
        shariaBasis = "Membaca Al-Qur'an minimal 1 halaman dan merenungi maknanya",
        neuroBenefit = "Melatih fokus mendalam (executive attention) & makna diri"
    ),
    NeuroSpiritualHabit(
        id = "JAGA_LISAN_DOPAMIN",
        title = "Jaga Lisan & Puasa Stimulasi",
        shariaBasis = "Menahan ghibah, keluhan, dan pandangan yang melalaikan",
        neuroBenefit = "Memperkuat kontrol impuls di korteks prefrontal (PFC)"
    ),
    NeuroSpiritualHabit(
        id = "SYUKUR_MUHASABAH",
        title = "Catatan Syukur & Maaf",
        shariaBasis = "Memaafkan sebelum tidur dan mensyukuri nikmat hari ini",
        neuroBenefit = "Membangun neuroplastisitas positif & kualitas tidur pulih"
    )
)

data class SakinahProtocol(
    val id: String,
    val title: String,
    val targetCondition: String,
    val dzikirPhrase: String,
    val dzikirMeaning: String,
    val inhaleSec: Int,
    val holdSec: Int,
    val exhaleSec: Int,
    val defaultCycles: Int,
    val neuroMechanism: String
)

val SAKINAH_PROTOCOLS: List<SakinahProtocol> = listOf(
    SakinahProtocol(
        id = "REDAKAN_AMARAH",
        title = "Redakan Amarah (Hilm)",
        targetCondition = "Untuk Ghadhab & Lonjakan Emosi",
        dzikirPhrase = "أَعُوذُ بِاللَّهِ مِنَ الشَّيْطَانِ الرَّجِيمِ",
        dzikirMeaning = "Aku berlindung kepada Allah dari godaan syaitan yang terkutuk",
        inhaleSec = 4,
        holdSec = 7,
        exhaleSec = 8,
        defaultCycles = 4,
        neuroMechanism = "Hembusan napas 8 detik memperlambat detak jantung melalui saraf vagus dan meredam amygdala hijack."
    ),
    SakinahProtocol(
        id = "LEPASKAN_CEMAS",
        title = "Lepaskan Cemas (Tawakkal)",
        targetCondition = "Untuk Qalaq & Pikiran Berlebih",
        dzikirPhrase = "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ",
        dzikirMeaning = "Cukuplah Allah menjadi penolong kami dan sebaik-baik pelindung",
        inhaleSec = 4,
        holdSec = 4,
        exhaleSec = 6,
        defaultCycles = 5,
        neuroMechanism = "Menyeimbangkan kembali sistem saraf simpatik dan parasimpatik serta memutus ruminasi Default Mode Network."
    ),
    SakinahProtocol(
        id = "DETOX_RIYA_HASAD",
        title = "Ikhlas & Lapang Dada",
        targetCondition = "Untuk Riya, Hasad & Perbandingan Sosial",
        dzikirPhrase = "اللَّهُمَّ طَهِّرْ قَلْبِي وَأَخْلِصْ عَمَلِي",
        dzikirMeaning = "Ya Allah, sucikan hatiku dan ikhlaskan amalku hanya untuk-Mu",
        inhaleSec = 5,
        holdSec = 2,
        exhaleSec = 5,
        defaultCycles = 6,
        neuroMechanism = "Coherent breathing 5-5 menyinkronkan variabilitas detak jantung (HRV) dan menumbuhkan empati."
    ),
    SakinahProtocol(
        id = "MUHASABAH_TIDUR",
        title = "Hening Istighfar Malam",
        targetCondition = "Untuk Ghaflah & Penutup Hari",
        dzikirPhrase = "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
        dzikirMeaning = "Aku memohon ampun kepada Allah Yang Maha Agung dan bertaubat kepada-Nya",
        inhaleSec = 4,
        holdSec = 3,
        exhaleSec = 7,
        defaultCycles = 5,
        neuroMechanism = "Menurunkan tonus simpatik menjelang tidur sehingga konsolidasi memori dan pelepasan beban emosional berjalan pulih."
    )
)

data class DailyHikmah(
    val title: String,
    val ayahOrHadith: String,
    val source: String,
    val neuroBridge: String
)

val DAILY_HIKMAH_LIST: List<DailyHikmah> = listOf(
    DailyHikmah(
        title = "Konsistensi Kecil yang Mengubah Struktur Hati & Otak",
        ayahOrHadith = "Amalan yang paling dicintai oleh Allah adalah yang dilakukan secara konsisten (dawam), meskipun sedikit.",
        source = "HR. Bukhari & Muslim",
        neuroBridge = "Dalam neuroscience, pengulangan harian membangun mielinisasi jalur saraf baru (neuroplastisitas) sehingga kebiasaan baik menjadi respons alami tanpa beban berat."
    ),
    DailyHikmah(
        title = "Jeda Muhasabah Sebelum Bereaksi",
        ayahOrHadith = "Hisablah dirimu sebelum engkau dihisab, dan timbanglah amalmu sebelum ditimbang.",
        source = "Atsar Umar bin Khattab radhiyallahu 'anhu",
        neuroBridge = "Menamai emosi secara sadar (affect labeling) memindahkan aktivitas dari amigdala yang reaktif ke korteks prefrontal yang bijaksana."
    ),
    DailyHikmah(
        title = "Syukur Sebagai Penawar Bias Negatif Otak",
        ayahOrHadith = "Jika kamu bersyukur, pasti Kami akan menambah (nikmat) kepadamu.",
        source = "QS. Ibrahim [14]: 7",
        neuroBridge = "Otak manusia memiliki 'negativity bias' bawaan. Menuliskan syukur setiap malam melatih sistem aktivasi retikuler (RAS) untuk peka terhadap karunia Allah."
    )
)

fun qalbScoreLabel(score: Long): String = when (score.toInt()) {
    1 -> "Gelisah Berat"
    2 -> "Resah & Lelah"
    3 -> "Berjuang Menjaga"
    4 -> "Tenang & Sadar"
    else -> "Qalbun Salim"
}
