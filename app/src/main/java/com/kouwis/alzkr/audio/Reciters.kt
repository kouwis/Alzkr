package com.kouwis.alzkr.audio

import android.content.Context
import com.kouwis.alzkr.data.t

/**
 * The reciters, each a folder of verse-by-verse recordings on everyayah.com
 * (https://everyayah.com/data/<folder>/SSSAAA.mp3), and where else the same voice is (all checked
 * by scripts/check_reciters.py): [mirror] the same folder on quranicaudio.com's mirror, [qdc] the
 * folder on quran.com's (verses.quran.com/<qdc>/SSSAAA.mp3), [alt] his other folder on everyayah.com
 * (a lower bit rate). A verse is tried from each in turn (QuranAudio.urls).
 */
data class Reciter(
    val id: String, val arName: String, val arStyle: String, val folder: String,
    val alt: String? = null, val qdc: String? = null, val mirror: Boolean = true,
) {
    val name: String get() = t(arName)
    val style: String get() = t(arStyle)
}

object Reciters {
    val all = listOf(
        Reciter("basit_murattal", "عبد الباسط عبد الصمد", "مرتل", "Abdul_Basit_Murattal_192kbps", alt = "Abdul_Basit_Murattal_64kbps", qdc = "AbdulBaset/Murattal/mp3"),
        Reciter("basit_mujawwad", "عبد الباسط عبد الصمد", "مجود", "Abdul_Basit_Mujawwad_128kbps", qdc = "AbdulBaset/Mujawwad/mp3"),
        Reciter("husary", "محمود خليل الحصري", "مرتل", "Husary_128kbps", alt = "Husary_64kbps"),
        Reciter("husary_muallim", "محمود خليل الحصري", "المصحف المعلم", "Husary_Muallim_128kbps"),
        Reciter("husary_mujawwad", "محمود خليل الحصري", "مجود", "Husary_128kbps_Mujawwad", alt = "Husary_Mujawwad_64kbps"),
        Reciter("minshawi", "محمد صديق المنشاوي", "مرتل", "Minshawy_Murattal_128kbps", qdc = "Minshawi/Murattal/mp3"),
        Reciter("minshawi_mujawwad", "محمد صديق المنشاوي", "مجود", "Minshawy_Mujawwad_192kbps", alt = "Minshawy_Mujawwad_64kbps", qdc = "Minshawi/Mujawwad/mp3"),
        Reciter("banna", "محمود علي البنا", "مرتل", "Mahmoud_Ali_Al_Banna_32kbps", alt = "mahmoud_ali_al_banna_32kbps", mirror = false),
        Reciter("tablawi", "محمد محمود الطبلاوي", "مرتل", "Mohammad_al_Tablaway_128kbps", alt = "Mohammad_al_Tablaway_64kbps"),
        Reciter("mustafa_ismail", "مصطفى إسماعيل", "مجود", "Mustafa_Ismail_48kbps", mirror = false),
        Reciter("alafasy", "مشاري راشد العفاسي", "مرتل", "Alafasy_128kbps", alt = "Alafasy_64kbps", qdc = "Alafasy/mp3"),
        Reciter("ajamy", "أحمد بن علي العجمي", "مرتل", "Ahmed_ibn_Ali_al-Ajamy_128kbps_ketaballah.net", alt = "Ahmed_ibn_Ali_al-Ajamy_64kbps_QuranExplorer.Com", mirror = false),
        Reciter("sudais", "عبد الرحمن السديس", "مرتل", "Abdurrahmaan_As-Sudais_192kbps", alt = "Abdurrahmaan_As-Sudais_64kbps", qdc = "Sudais/mp3"),
        Reciter("shuraim", "سعود الشريم", "مرتل", "Saood_ash-Shuraym_128kbps", alt = "Saood_ash-Shuraym_64kbps", qdc = "Shuraym/mp3"),
        Reciter("maher", "ماهر المعيقلي", "مرتل", "MaherAlMuaiqly128kbps", alt = "Maher_AlMuaiqly_64kbps", mirror = false),
        Reciter("dosari", "ياسر الدوسري", "مرتل", "Yasser_Ad-Dussary_128kbps"),
        Reciter("qatami", "ناصر القطامي", "مرتل", "Nasser_Alqatami_128kbps", mirror = false),
        Reciter("shatri", "أبو بكر الشاطري", "مرتل", "Abu_Bakr_Ash-Shaatree_128kbps", alt = "Abu_Bakr_Ash-Shaatree_64kbps", qdc = "Shatri/mp3"),
        Reciter("hudhaify", "علي الحذيفي", "مرتل", "Hudhaify_128kbps", alt = "Hudhaify_64kbps"),
        Reciter("ayyub", "محمد أيوب", "مرتل", "Muhammad_Ayyoub_128kbps", alt = "Muhammad_Ayyoub_64kbps"),
        Reciter("jibreel", "محمد جبريل", "مرتل", "Muhammad_Jibreel_128kbps", alt = "Muhammad_Jibreel_64kbps"),
        Reciter("ali_jaber", "علي جابر", "مرتل", "Ali_Jaber_64kbps", mirror = false),
        Reciter("ghamdi", "سعد الغامدي", "مرتل", "Ghamadi_40kbps"),
        Reciter("basfar", "عبد الله بصفر", "مرتل", "Abdullah_Basfar_192kbps", alt = "Abdullah_Basfar_64kbps"),
        Reciter("rifai", "هاني الرفاعي", "مرتل", "Hani_Rifai_192kbps", alt = "Hani_Rifai_64kbps", qdc = "Rifai/mp3"),
        Reciter("fares", "فارس عباد", "مرتل", "Fares_Abbad_64kbps", mirror = false),
    )

    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: all.first()

    /**
     * Reciters whose recordings on everyayah.com do not cover the whole Quran (checked verse by verse,
     * scripts/check_reciters.py): the surahs they have. Mustafa Ismail: al-Fatiha, al-Baqara, and
     * al-Ahqaf to an-Nas (in al-Muddaththir and an-Naba' a few verses are missing too).
     */
    private val partial: Map<String, Set<Int>> = mapOf(
        "mustafa_ismail" to ((1..2) + (46..114)).toSet(),
    )

    /** whether [r] has surah [s] at all */
    fun has(r: Reciter, s: Int) = partial[r.id]?.contains(s) ?: true

    /** what a partial reciter has, said for the reader (empty for the others) */
    fun coverage(r: Reciter): String = if (r.id in partial) com.kouwis.alzkr.data.t("الفاتحة والبقرة، ومن الأحقاف إلى الناس") else ""

    private fun sp(context: Context) = context.getSharedPreferences("quran_audio", Context.MODE_PRIVATE)
    fun current(context: Context) = byId(sp(context).getString("reciter", null))
    fun choose(context: Context, id: String) = sp(context).edit().putString("reciter", id).apply()

    /** Grouped by reciter: one name, his styles. */
    val byName: List<Pair<String, List<Reciter>>> get() = all.groupBy { it.arName }.toList()


    /** The number of verses in each surah. */
    val ayahs = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )
}
