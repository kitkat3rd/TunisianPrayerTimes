package com.tunisianprayertimes.adhkar

/**
 * The «انصحني» readings for daily reminders and on-demand browsing in «عباداتي».
 * Quoted texts and references are separate from the app's titles, optional reflections and suggested actions.
 * Qur'an excerpts use the bundled Qaloun text (later Madani verse count).
 * Hadith wording, excerpts and normalization are documented in docs/adhkar-sources.md.
 * Source notes summarize the linked commentaries and explain the excerpts and numbering.
 */
object DeathRemembranceTexts {

    data class Remembrance(
        val id: String,
        val quran: Boolean,
        val text: String,
        val reference: String,
        val deed: String,
        val title: String,
        val reflection: String? = null,
        val sourceUrl: String? = null,
        val sourceNote: String? = null,
        val sourceLinks: List<DhikrSourceLink> = emptyList(),
        val attribution: String? = null,
    )

    // Tafsir links use the Kufan verse count of the source pages.
    private fun saadi(surah: Int, ayah: Int, label: String = "تفسير السعدي") =
        DhikrSourceLink(label, "https://quran.ksu.edu.sa/tafseer/saadi/sura$surah-aya$ayah.html")

    // Reading shown by notifications sent before this slot changed to the report of Sahl ibn Sa'd.
    private val tirmidhi2307 = Remembrance("tirmidhi_2307", quran = false,
        text = "عَنْ أَبِي هُرَيْرَةَ، قَالَ قَالَ رَسُولُ اللَّهِ ﷺ «أَكْثِرُوا ذِكْرَ هَاذِمِ اللَّذَّاتِ». يَعْنِي الْمَوْتَ.",
        reference = "سنن الترمذي 2307؛ قال الألباني: حسن صحيح (صحيح الترغيب والترهيب 3333)",
        title = "تذكّر انقطاع اللذّات",
        deed = "تذكّر الموت اليوم، وبادر بعملٍ صالح تحبّ أن تلقى الله به.",
        sourceUrl = "https://sunnah.com/tirmidhi:2307",
        sourceNote = "هاذم اللذّات هو قاطعها، والمراد به الموت. عبارة «يعني الموت» تفسير بعد كلام النبي ﷺ.",
        sourceLinks = listOf(
            DhikrSourceLink("الألباني: صحيح الترغيب 3333، حسن صحيح", "https://shamela.ws/book/171/1642"),
            DhikrSourceLink("حديث «أكثروا ذكر هاذم اللذات» وشرحه", "https://diwanalsunnah.com/ar/hadith/tirmidhi/2229"),
        ))

    private val originalReadings: List<Remembrance> = listOf(
        Remembrance("tabarani_5941", quran = false,
            text = "عَنْ سَهْلِ بْنِ سَعْدٍ السَّاعِدِيِّ رضي الله عنه أَنَّ رَجُلًا مِنَ الصَّحَابَةِ مَاتَ، فَأَثْنَوْا عَلَيْهِ وَذَكَرُوا عِبَادَتَهُ. فَقَالَ النَّبِيُّ ﷺ: «هَلْ كَانَ يُكْثِرُ ذِكْرَ الْمَوْتِ؟» قَالُوا: لَا. قَالَ: «فَهَلْ كَانَ يَدَعُ كَثِيرًا مِمَّا يَشْتَهِي؟» قَالُوا: لَا. قَالَ: «مَا بَلَغَ صَاحِبُكُمْ كَثِيرًا مِمَّا تَذْهَبُونَ إِلَيْهِ».",
            reference = "الطبراني 5941",
            title = "تذكّر الموت",
            deed = "إذا شغلك ما تحبّ عن طاعة، فتذكّر الموت وقدّم الطاعة.",
            sourceUrl = "https://islamweb.net/ar/library/content/84/5895/?idfrom=&idto=&start=",
            sourceNote = "تجمع الرواية بين ذكر الموت وترك بعض ما تشتهيه النفس. اختُصر سياقها، وحسّن المنذري إسنادها وضعّفها الألباني.",
            sourceLinks = listOf(
                DhikrSourceLink("المنذري: الترغيب والترهيب", "https://dorar.net/h/2Yw5a4L6"),
                DhikrSourceLink("الألباني: السلسلة الضعيفة 6507", "https://www.aqeedeh.com/book_files/pdf/ar/selselah-ahadith-zayfah-14-Ar-PDF.pdf"),
                DhikrSourceLink("حديث «أكثروا ذكر هاذم اللذات» وشرحه", "https://diwanalsunnah.com/ar/hadith/tirmidhi/2229"),
            )),
        Remembrance("al_mulk_2", quran = true,
            text = "",
            reference = "الملك 2",
            title = "أحسِن عملك لله",
            deed = "اختر عملًا صالحًا اليوم، وأدّه بإتقان ابتغاء رضا الله.",
            sourceNote = "خلق الله الموت والحياة ليختبر عباده في حسن أعمالهم. والعمل الحسن يجمع الإخلاص لله وموافقة أمره.",
            sourceLinks = listOf(
                saadi(67, 2),
            )),
        Remembrance("muslim_2877", quran = false,
            text = "عَنْ جَابِرٍ رضي الله عنه قَالَ: سَمِعْتُ النَّبِيَّ ﷺ قَبْلَ وَفَاتِهِ بِثَلَاثٍ يَقُولُ: «لَا يَمُوتَنَّ أَحَدُكُمْ إِلَّا وَهُوَ يُحْسِنُ بِاللهِ الظَّنَّ».",
            reference = "صحيح مسلم 2877",
            title = "أحسِن الظنّ بالله",
            deed = "إذا أثقلك تقصيرك، فارجُ رحمة الله واسأله المغفرة والعون على الإصلاح.",
            reflection = "بأيّ دعاء تستعين حين يغلبك الخوف من ذنوبك؟",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3779",
            sourceNote = "دعا النبي ﷺ قبيل وفاته إلى حسن الظنّ بالله عند الموت، بأن يرجو العبد رحمته وعفوه.",
            sourceLinks = listOf(
                DhikrSourceLink("النووي: حسن الظنّ بالله عند الموت", "https://hadithunlocked.com/sharh/muslim-nawawi/muslim%3A2877c"),
            )),
        Remembrance("al_hashr_18", quran = true,
            text = "",
            reference = "الحشر 18",
            title = "راجع ما قدّمت لآخرتك",
            deed = "راجع عملًا من يومك، واحمد الله على خير وفّقك إليه أو تدارك تقصيرًا.",
            reflection = "أيّ عمل من يومك تحبّ أن تلقى الله به؟",
            sourceNote = "الغد في الآية هو يوم القيامة. تدعو الآية إلى محاسبة النفس على ما قدّمته والاستعداد للقاء الله.",
            sourceLinks = listOf(
                saadi(59, 18),
            )),
        Remembrance("bukhari_2449", quran = false,
            text = "عَنْ أَبِي هُرَيْرَةَ رضي الله عنه قَالَ قَالَ رَسُولُ اللَّهِ ﷺ «مَنْ كَانَتْ لَهُ مَظْلَمَةٌ لأَحَدٍ مِنْ عِرْضِهِ أَوْ شَيْءٍ فَلْيَتَحَلَّلْهُ مِنْهُ الْيَوْمَ، قَبْلَ أَنْ لاَ يَكُونَ دِينَارٌ وَلاَ دِرْهَمٌ، إِنْ كَانَ لَهُ عَمَلٌ صَالِحٌ أُخِذَ مِنْهُ بِقَدْرِ مَظْلَمَتِهِ، وَإِنْ لَمْ تَكُنْ لَهُ حَسَنَاتٌ أُخِذَ مِنْ سَيِّئَاتِ صَاحِبِهِ فَحُمِلَ عَلَيْهِ».",
            reference = "صحيح البخاري 2449",
            title = "رُدّ الحقوق إلى أهلها",
            deed = "رُدّ ما أخذته ظلمًا، وأصلح ما استطعت من أذى كلامك.",
            reflection = "هل بقي لأحد عندك مال أو حقّ تستطيع أن تؤدّيه اليوم؟",
            sourceUrl = "https://sunnah.com/bukhari:2449",
            sourceNote = "تشمل المظلمة المال والعِرض وغيرهما. يحثّ الحديث على ردّ الحقوق في الدنيا قبل أن يُقتصّ للمظلوم بالحسنات والسيئات.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر: فتح الباري", "https://bukhari-pedia.net/book/scr_fth/3492"),
            )),
        Remembrance("an_nahl_32", quran = true,
            text = "",
            reference = "النحل 32",
            title = "اسأل الله حسن الخاتمة",
            deed = "اسأل الله الثبات على طاعته، وحافظ على عملٍ صالح تداوم عليه.",
            sourceNote = "تبشّر الملائكةُ أهلَ التقوى عند الوفاة بالسلام والجنّة، وقد وفّقهم الله في حياتهم للإيمان والعمل الصالح.",
            sourceLinks = listOf(
                saadi(16, 32),
            )),
        Remembrance("ibnmajah_4171", quran = false,
            text = "عَنْ أَبِي أَيُّوبَ، قَالَ جَاءَ رَجُلٌ إِلَى النَّبِيِّ ﷺ فَقَالَ يَا رَسُولَ اللَّهِ عَلِّمْنِي وَأَوْجِزْ. قَالَ «إِذَا قُمْتَ فِي صَلاَتِكَ فَصَلِّ صَلاَةَ مُوَدِّعٍ وَلاَ تَكَلَّمْ بِكَلاَمٍ تَعْتَذِرُ مِنْهُ وَأَجْمِعِ الْيَأْسَ عَمَّا فِي أَيْدِي النَّاسِ».",
            reference = "سنن ابن ماجه 4171؛ حسّنه الألباني؛ وانظر السلسلة الصحيحة 401",
            title = "صلِّ صلاة مودّع",
            deed = "صلِّ صلاتك المقبلة كأنها آخر صلاة لك، وتمهّل في ركوعك وسجودك.",
            reflection = "ما الذي يمكنك أن تتركه قبل الصلاة لتقبل عليها بقلبك؟",
            sourceUrl = "https://sunnah.com/ibnmajah:4171",
            sourceNote = "صلاة المودّع أن تصلّي كأنها آخر صلاة لك. وتشمل الوصيّة حفظ اللسان وترك التطلّع إلى ما في أيدي الناس. بحث الألباني تقوّي الرواية بالشواهد في السلسلة الصحيحة 401، ولفظ «حسن» منقول عنه في الفهرس المرفق.",
            sourceLinks = listOf(
                DhikrSourceLink("الألباني، السلسلة الصحيحة 401: النص وبحث الإسناد", "https://shamela.ws/book/9442/753"),
                DhikrSourceLink("تتمة بحث الإسناد والشواهد", "https://shamela.ws/book/9442/754"),
                DhikrSourceLink("نقل حكم الألباني «حسن» في فهرس رقمي", "https://raw.githubusercontent.com/fawazahmed0/hadith-api/1/editions/ara-ibnmajah/4171.json"),
                DhikrSourceLink("السندي: حاشية على سنن ابن ماجه", "https://diwanalsunnah.com/ar/hadith/ibnmajah/4161"),
            )),
        Remembrance("an_najm_38", quran = true,
            text = "",
            reference = "النجم 38",
            title = "اسعَ لآخرتك",
            deed = "ابدأ اليوم طاعةً أجّلتها وتستطيع فعلها الآن.",
            sourceNote = "تتحدّث الآية عن جزاء الإنسان على سعيه، وتأتي بعد بيان أن أحدًا لا يحمل ذنب غيره. الرقم في رابط التفسير 39.",
            sourceLinks = listOf(
                saadi(53, 39),
            )),
        Remembrance("muslim_2759", quran = false,
            text = "عَنْ أَبِي مُوسَى رضي الله عنه عَنِ النَّبِيِّ ﷺ قَالَ: «إِنَّ اللهَ عَزَّ وَجَلَّ يَبْسُطُ يَدَهُ بِاللَّيْلِ لِيَتُوبَ مُسِيءُ النَّهَارِ، وَيَبْسُطُ يَدَهُ بِالنَّهَارِ لِيَتُوبَ مُسِيءُ اللَّيْلِ، حَتَّى تَطْلُعَ الشَّمْسُ مِنْ مَغْرِبِهَا».",
            reference = "صحيح مسلم 2759",
            title = "لا تؤجّل التوبة",
            deed = "اترك الذنب الآن، واستغفر الله نادمًا عليه، واعزم ألّا تعود إليه.",
            reflection = "ما الذي يعينك على ترك هذا الذنب إذا تكرّر سببه؟",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/4318",
            sourceNote = "يقبل الله توبة المسيء ليلًا ونهارًا إلى أن تطلع الشمس من مغربها. وإذا تعلّق الذنب بحقّ لأحد، فمن التوبة أداء حقّه.",
            sourceLinks = listOf(
                DhikrSourceLink("النووي: باب التوبة", "https://www.islamweb.net/ar/library/content/402/15/index.php"),
                DhikrSourceLink("ابن عاشور: معنى ترك الإصرار", "https://quran-tafsir.net/ashour/sura3-aya135.html"),
                DhikrSourceLink("النووي: شرح حديث قبول التوبة في الليل والنهار", "https://ar.assabile.com/hadith/muslim/2759a"),
            )),
        Remembrance("az_zumar_50_51", quran = true,
            text = "",
            reference = "الزمر 50–51",
            title = "لا تيأس من رحمة الله",
            deed = "مهما كثرت ذنوبك، ارجع إلى الله اليوم واستغفره واترك ما أذنبت به.",
            sourceNote = "تنهى الآيتان عن اليأس من رحمة الله، وتدعوان إلى الرجوع إليه بالتوبة والطاعة. رقما الآيتين في التفسير 53 و54.",
            sourceLinks = listOf(
                saadi(39, 53, "تفسير السعدي · الآية 53"),
                saadi(39, 54, "تفسير السعدي · الآية 54"),
            )),
        Remembrance("bukhari_6412", quran = false,
            text = "عَنِ ابْنِ عَبَّاسٍ رضي الله عنهما قَالَ: قَالَ النَّبِيُّ ﷺ: «نِعْمَتَانِ مَغْبُونٌ فِيهِمَا كَثِيرٌ مِنَ النَّاسِ: الصِّحَّةُ وَالفَرَاغُ».",
            reference = "صحيح البخاري 6412",
            title = "اغتنم صحّتك وفراغك",
            deed = "الصحة والفراغ نعمتان من عند الله، أحسن استغلالهما ولا تكن من الغافلين اللاهين.",
            reflection = "في أيّ وقت من يومك تستطيع أن تجعل للخير نصيبًا؟",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/5449",
            sourceNote = "شبّه الحديث من يضيّع فرصة العمل في صحّته وفراغه بمن يخسر في تجارة. يغتنم العبد هاتين النعمتين بالطاعة قبل أن يفقدهما.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر: فتح الباري", "https://ar.assabile.com/hadith/bukhari/6412"),
            )),
        Remembrance("yasin_11", quran = true,
            text = "",
            reference = "يس 11",
            title = "خُطاك إلى المسجد تُكتب",
            deed = "إذا تيسّر لك، فامشِ إلى صلاة الجماعة واحتسب الأجر من أول خطوة.",
            sourceNote = "تثبت الآية البعث للحساب، وأن الله يكتب الأعمال وآثارها من خير أو شر. ومن الآثار خُطى المصلّين إلى المسجد، كما في حديث بني سَلِمة. رقمها 12 في العدّ الشائع في مصاحف حفص.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن كثير", "https://quran.ksu.edu.sa/tafseer/katheer/sura36-aya12.html"),
                DhikrSourceLink("حديث بني سَلِمة · صحيح مسلم 665", "https://sunnah.com/muslim:665b"),
            )),
        Remembrance("muslim_1631", quran = false,
            text = "عَنْ أَبِي هُرَيْرَةَ، أَنَّ رَسُولَ اللَّهِ ﷺ قَالَ «إِذَا مَاتَ الإِنْسَانُ انْقَطَعَ عَنْهُ عَمَلُهُ إِلاَّ مِنْ ثَلاَثَةٍ إِلاَّ مِنْ صَدَقَةٍ جَارِيَةٍ أَوْ عِلْمٍ يُنْتَفَعُ بِهِ أَوْ وَلَدٍ صَالِحٍ يَدْعُو لَهُ».",
            reference = "صحيح مسلم 1631",
            title = "تعلَّم وعلِّم",
            deed = "علّم غيرك آيةً أو حديثًا أو مسألةً فقهيةً.",
            reflection = "من يمكنك أن تعلّمه اليوم شيئًا تعلّمته؟",
            sourceUrl = "https://sunnah.com/muslim:1631",
            sourceNote = "يبيّن الحديث أن ثواب العلم يستمرّ بعد موت صاحبه ما دام الناس ينتفعون به.",
            sourceLinks = listOf(
                DhikrSourceLink("النووي: شرح صحيح مسلم", "https://diwanalsunnah.com/ar/hadith/muslim/3084"),
            )),
        Remembrance("al_hashr_10", quran = true,
            text = "",
            reference = "الحشر 10",
            title = "طهّر قلبك من الغِلّ",
            deed = "ادعُ لإخوانك المؤمنين، واسأل الله أن يطهّر قلبك من الغِلّ. وإذا اختلفتَ مع أحدهم، فقل له أحسن ما تستطيع، حتى لا يُفسد الشيطان ما بينكما.",
            sourceNote = "في الحشر دعاءٌ بالمغفرة لمن سبقنا بالإيمان، وبسلامة القلب لجميع المؤمنين. وفي الإسراء توجيهٌ إلى أحسن الكلام دفعًا لنزغ الشيطان.",
            sourceLinks = listOf(
                saadi(59, 10, "تفسير السعدي للحشر ١٠"),
                DhikrSourceLink("تفسير الطبري للإسراء ٥٣", "https://quran.ksu.edu.sa/tafseer/tabary/sura17-aya53.html"),
            )),
        Remembrance("muslim_1844", quran = false,
            text = "عَنْ عَبْدِ اللَّهِ بْنِ عَمْرِو بْنِ الْعَاصِ رضي الله عنهما قَالَ: قَالَ رَسُولُ اللَّهِ ﷺ «… فَمَنْ أَحَبَّ أَنْ يُزَحْزَحَ عَنِ النَّارِ وَيَدْخُلَ الْجَنَّةَ فَلْتَأْتِهِ مَنِيَّتُهُ وَهُوَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ وَلْيَأْتِ إِلَى النَّاسِ الَّذِي يُحِبُّ أَنْ يُؤْتَى إِلَيْهِ».",
            reference = "صحيح مسلم 1844",
            title = "عامِل الناس بإنصاف",
            deed = "إذا اختلفت مع أحد، فاسمع له وأعطه من الإنصاف ما تحبّ أن يعطيك.",
            sourceUrl = "https://sunnah.com/muslim:1844a",
            sourceNote = "هذا مقتطف من حديث أطول. جمع فيه النبي ﷺ بين الثبات على الإيمان بالله واليوم الآخر ومعاملة الناس بما يحبّ المرء أن يُعامَل به.",
            sourceLinks = listOf(
                DhikrSourceLink("النووي: شرح صحيح مسلم", "https://www.islamweb.net/ar/library/content/53/5595/?idfrom=&idto=&start="),
            )),
        Remembrance("al_munafiqun_10_11", quran = true,
            text = "",
            reference = "المنافقون 10–11",
            title = "ما الذي ستفكّر فيه وأنت على فراش الموت؟",
            deed = "تُبْ إلى الله اليوم، وبادِرْ بالصَّدقة ولو بالقليل.",
            sourceNote = "تدعو الآيتان إلى الإنفاق ممّا رزق الله قبل حلول الأجل. ويشمل الإنفاق الزكاة والنفقات الواجبة وصدقة التطوّع.",
            sourceLinks = listOf(
                saadi(63, 10, "تفسير السعدي · الآية 10"),
                saadi(63, 11, "تفسير السعدي · الآية 11"),
            )),
        Remembrance("bukhari_6416", quran = false,
            text = "عَنْ عَبْدِ اللَّهِ بْنِ عُمَرَ رضي الله عنهما قَالَ أَخَذَ رَسُولُ اللَّهِ ﷺ بِمَنْكِبِي فَقَالَ «كُنْ فِي الدُّنْيَا كَأَنَّكَ غَرِيبٌ، أَوْ عَابِرُ سَبِيلٍ». وَكَانَ ابْنُ عُمَرَ يَقُولُ إِذَا أَمْسَيْتَ فَلاَ تَنْتَظِرِ الصَّبَاحَ، وَإِذَا أَصْبَحْتَ فَلاَ تَنْتَظِرِ الْمَسَاءَ، وَخُذْ مِنْ صِحَّتِكَ لِمَرَضِكَ، وَمِنْ حَيَاتِكَ لِمَوْتِكَ.",
            reference = "صحيح البخاري 6416",
            title = "تزوَّد للآخرة",
            deed = "كُنْ في الدنيا كأنَّك غريبٌ أو عابرُ سبيلٍ.",
            sourceUrl = "https://sunnah.com/bukhari:6416",
            sourceNote = "شبّه النبي ﷺ مقام الإنسان في الدنيا بمقام الغريب أو المسافر. ومن قول ابن عمر بعده أن يغتنم المرء صحّته وحياته للعمل.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن رجب: جامع العلوم والحكم", "https://www.islamweb.net/ar/library/content/81/42/?idfrom=&idto=&start="),
            )),
        Remembrance("al_baqara_280", quran = true,
            text = "",
            reference = "البقرة 280",
            title = "استحضِر يوم الحساب",
            deed = "اتَّقِ اللهَ في معاملاتِكَ، وأعطِ كلَّ ذي حقٍّ حقَّهُ.",
            sourceNote = "تختم الآية أحكامًا في المال والدَّين بالتذكير بالرجوع إلى الله، حيث يوفّى كلّ إنسان جزاء عمله دون ظلم. الرقم في التفسير 281.",
            sourceLinks = listOf(
                saadi(2, 281),
            )),
        Remembrance("muslim_963", quran = false,
            text = "«اللهم اغفر له وارحمه، وعافه واعف عنه …».",
            reference = "صحيح مسلم 963؛ مقتطف من دعاء الجنازة",
            title = "ادعُ لمن فقدت",
            deed = "ادعُ لمن مات لك بالمغفرة والرحمة، وزُر قبره.",
            reflection = "من كان له عليك فضل وتحبّ أن تدعو له اليوم؟",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/65560",
            sourceNote = "هذا جزء من دعاء النبي ﷺ في صلاة الجنازة، رواه عوف بن مالك. وورد الحثّ على زيارة القبور في حديث آخر.",
            sourceLinks = listOf(
                DhikrSourceLink("زيارة القبور · صحيح مسلم 976", "https://sunnah.com/muslim:976b"),
            )),
        Remembrance("al_anbiya_35", quran = true,
            text = "",
            reference = "الأنبياء 35",
            title = "في الشدّة وفي الرخاء",
            deed = "إذا ضاق عليك أمرٌ فاستعن بالله واصبر، وإذا اتّسع لك رزقٌ فاشكر الله.",
            sourceNote = "يبتلي الله عباده بما يسرّهم وبما يشقّ عليهم، ثم يرجعون إليه فيجازيهم على أعمالهم.",
            sourceLinks = listOf(
                saadi(21, 35),
            )),
        Remembrance("bukhari_2738", quran = false,
            text = "عَنْ عَبْدِ اللَّهِ بْنِ عُمَرَ رضي الله عنهما أَنَّ رَسُولَ اللَّهِ ﷺ قَالَ «مَا حَقُّ امْرِئٍ مُسْلِمٍ لَهُ شَيْءٌ، يُوصِي فِيهِ يَبِيتُ لَيْلَتَيْنِ، إِلاَّ وَوَصِيَّتُهُ مَكْتُوبَةٌ عِنْدَهُ».",
            reference = "صحيح البخاري 2738",
            title = "دوّن ما عليك من حقوق",
            deed = "اكتب ما عليك من دَين أو أمانة في موضعٍ يعرفه من تثق به.",
            sourceUrl = "https://sunnah.com/bukhari:2738",
            sourceNote = "يحثّ الحديث من له أمر يحتاج إلى وصيّة على المبادرة بكتابتها. ومن أمثلة ذلك حفظ الديون والأمانات التي قد تخفى على أهله.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر وغيره: شروح حديث الوصيّة", "https://diwanalsunnah.com/ar/hadith/bukhari/2533"),
            )),
        Remembrance("at_tahrim_8", quran = true,
            text = "",
            reference = "التحريم 8",
            title = "تُب إلى الله بصدق",
            deed = "إن ندمت على ذنب، فاتركه واعزم ألّا تعود إليه، ورُدّ ما ضيّعت من حقوق.",
            sourceNote = "التوبة النصوح رجوعٌ صادقٌ إلى الله. وقد وعد الله التائبين بتكفير السيئات ودخول الجنّة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي", "https://quran.com/ar/at-tahrim/8/tafsirs/ar-tafseer-al-saddi"),
            )),
        Remembrance("ibnmajah_4259", quran = false,
            text = "عَنِ ابْنِ عُمَرَ، أَنَّهُ قَالَ: كُنْتُ مَعَ رَسُولِ اللَّهِ ﷺ فَجَاءَهُ رَجُلٌ مِنَ الأَنْصَارِ فَسَلَّمَ عَلَى النَّبِيِّ ﷺ ثُمَّ قَالَ: يَا رَسُولَ اللَّهِ أَيُّ الْمُؤْمِنِينَ أَفْضَلُ قَالَ: «أَحْسَنُهُمْ خُلُقًا». قَالَ فَأَيُّ الْمُؤْمِنِينَ أَكْيَسُ قَالَ: «أَكْثَرُهُمْ لِلْمَوْتِ ذِكْرًا وَأَحْسَنُهُمْ لِمَا بَعْدَهُ اسْتِعْدَادًا أُولَئِكَ الأَكْيَاسُ».",
            reference = "سنن ابن ماجه 4259؛ حسّنه الألباني (صحيح الترغيب والترهيب 3335)",
            title = "استعدّ بحُسن الخُلُق",
            deed = "ابدأ اليوم بإصلاح خُلُقٍ يؤذي من حولك، كحدّة الكلام عند الغضب.",
            sourceUrl = "https://sunnah.com/ibnmajah:4259",
            sourceNote = "جمع الحديث بين فضل حسن الخُلُق وذكر الموت والاستعداد لما بعده. حكم الألباني «حسن» عند بداية الحديث 3335، وتتمة النص في الصفحة التالية.",
            sourceLinks = listOf(
                DhikrSourceLink("الألباني: صحيح الترغيب 3335، حسن", "https://shamela.ws/book/171/1642"),
                DhikrSourceLink("تتمة نص الحديث 3335", "https://shamela.ws/book/171/1643"),
                DhikrSourceLink("السندي: حاشية على سنن ابن ماجه", "https://www.islamweb.com/ar/library/content/54/7844/باب-ذكر-الموت-والاستعداد-له"),
            )),
        Remembrance("al_imran_185", quran = true,
            text = "",
            reference = "آل عمران 185",
            title = "اطلب الفوز الباقي",
            deed = "إذا شغلك متاعٌ عابر عن طاعة، فقدّم ما ترجو به النجاة والجنّة.",
            sourceNote = "يوفّى الناس جزاء أعمالهم يوم القيامة. والفوز الذي تذكره الآية هو النجاة من النار ودخول الجنّة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي", "https://quran.com/ar/ali-imran/185/tafsirs/ar-tafseer-al-saddi"),
            )),
        Remembrance("muslim_1032", quran = false,
            text = "عَنْ أَبِي هُرَيْرَةَ، قَالَ أَتَى رَسُولَ اللَّهِ ﷺ رَجُلٌ فَقَالَ يَا رَسُولَ اللَّهِ أَيُّ الصَّدَقَةِ أَعْظَمُ فَقَالَ «أَنْ تَصَدَّقَ وَأَنْتَ صَحِيحٌ شَحِيحٌ تَخْشَى الْفَقْرَ وَتَأْمُلُ الْغِنَى وَلاَ تُمْهِلْ حَتَّى إِذَا بَلَغَتِ الْحُلْقُومَ قُلْتَ لِفُلاَنٍ كَذَا وَلِفُلاَنٍ كَذَا أَلاَ وَقَدْ كَانَ لِفُلاَنٍ».",
            reference = "صحيح مسلم 1032",
            title = "تصدّق وأنت صحيح",
            deed = "أخرج اليوم صدقةً في حدود استطاعتك، ولو كنت تدّخر لشيء تحبّه.",
            sourceUrl = "https://sunnah.com/muslim:1032a",
            sourceNote = "تزداد فضيلة الصدقة حين يبذلها المرء وهو صحيح، يحبّ أن يبقي ماله ويخشى الحاجة إليه. وفي الحديث حثّ على البذل قبل الاحتضار.",
            sourceLinks = listOf(
                DhikrSourceLink("النووي: شرح صدقة الصحيح الشحيح", "https://diwanalsunnah.com/ar/hadith/muslim/1714"),
            )),
        Remembrance("al_isra_53", quran = true,
            text = "",
            reference = "الإسراء 53",
            title = "اختر أحسن الكلام",
            deed = "حين تختلف مع أحد، قل ما يبيّن الحقّ بألطف عبارة تستطيعها.",
            sourceNote = "تأمر الآية باختيار أحسن الكلام. والكلمة الطيّبة تدفع ما يحاول الشيطان إثارته بين الناس من عداوة.",
            sourceLinks = listOf(
                saadi(17, 53),
            )),
        Remembrance("muslim_2960", quran = false,
            text = "عَنْ أَنَسِ بْنِ مَالِكٍ رضي الله عنه قَالَ: قَالَ رَسُولُ اللَّهِ ﷺ «يَتْبَعُ الْمَيِّتَ ثَلاَثَةٌ فَيَرْجِعُ اثْنَانِ وَيَبْقَى وَاحِدٌ يَتْبَعُهُ أَهْلُهُ وَمَالُهُ وَعَمَلُهُ فَيَرْجِعُ أَهْلُهُ وَمَالُهُ وَيَبْقَى عَمَلُهُ».",
            reference = "صحيح مسلم 2960",
            title = "قدّم عملًا يبقى",
            deed = "اعمل اليوم صالحًا تحبّ أن يصحبك بعد الموت، كإعانة محتاج.",
            sourceUrl = "https://sunnah.com/muslim:2960",
            sourceNote = "يبيّن الحديث أن الأهل والمال يفارقان الميت، ويبقى معه عمله الذي قدّمه في حياته.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر: فتح الباري، شرح الرواية في البخاري", "https://diwanalsunnah.com/ar/hadith/bukhari/6033"),
            )),
        Remembrance("ar_rahman_24_25", quran = true,
            text = "",
            reference = "الرحمن 24–25",
            title = "اعمل لوجه الله",
            deed = "أحسِن إلى أحد اليوم ابتغاء رضا الله، ولو لم يعلم بإحسانك أحد.",
            sourceNote = "تفنى الخلائق ويبقى الله ذو الجلال والإكرام. رقما الآيتين في التفسير 26 و27.",
            sourceLinks = listOf(
                saadi(55, 26, "تفسير السعدي · الآية 26"),
                saadi(55, 27, "تفسير السعدي · الآية 27"),
            )),
        Remembrance("muslim_976b", quran = false,
            text = "«… فَزُورُوا الْقُبُورَ فَإِنَّهَا تُذَكِّرُ الْمَوْتَ».",
            reference = "صحيح مسلم 976، مقتطف من الحديث",
            title = "زُر القبور وتذكّر الآخرة",
            deed = "إن تيسّرت لك زيارة المقبرة، فسلّم على أهلها وتذكّر رجوعك إلى الله.",
            sourceUrl = "https://sunnah.com/muslim:976b",
            sourceNote = "هذه خاتمة حديث زيارة النبي ﷺ قبر أمّه. جعل الحديث تذكّر الموت من مقاصد الزيارة، وورد السلام على أهل المقابر في حديث آخر.",
            sourceLinks = listOf(
                DhikrSourceLink("السلام والدعاء لأهل المقابر في صحيح مسلم 975", "https://sunnah.com/muslim:975"),
                DhikrSourceLink("النووي: شرح صحيح مسلم", "https://www.islamweb.net/ar/library/content/53/2735/باب-استئذان-النبي-صلى-الله-عليه-وسلم-ربه-عز-وجل-في-زيارة-قبر-أمه"),
            )),
        Remembrance("al_hadid_7", quran = true,
            text = "",
            reference = "الحديد 7",
            title = "أنفق ممّا رزقك الله",
            deed = "اجعل من المال الذي رزقك الله نصيبًا تعين به محتاجًا إن استطعت.",
            sourceNote = "المال الذي في يد الإنسان ممّا استخلفه الله فيه. تدعو الآية إلى الإيمان والإنفاق ممّا آتاه الله، وتعد المنفقين بالأجر.",
            sourceLinks = listOf(
                saadi(57, 7),
            )),
        Remembrance("muslim_2999", quran = false,
            text = "«عَجَبًا لِأَمْرِ الْمُؤْمِنِ إِنَّ أَمْرَهُ كُلَّهُ خَيْرٌ …».",
            reference = "صحيح مسلم 2999، مقتطف من الحديث",
            title = "اشكر واصبر",
            deed = "احمد الله على نعمةٍ حاضرة، واستعن به واحتسب الأجر فيما يشقّ عليك.",
            sourceUrl = "https://sunnah.com/muslim:2999",
            sourceNote = "هذا أول حديث صهيب، وفي تتمّته أن المؤمن ينال الخير بشكره عند النعمة وصبره عند الشدّة.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن عثيمين: شرح رياض الصالحين", "https://www.ibnuthaymeen.com/material/12888"),
            )),
        Remembrance("al_isra_24", quran = true,
            text = "",
            reference = "الإسراء 24",
            title = "ارحم والديك وادعُ لهما",
            deed = "أرفق بوالديك في كلامك وخدمتك، وادعُ لهما بالرحمة كما ربّياك صغيرًا.",
            sourceNote = "تأمر الآية بالتواضع للوالدين رحمةً بهما، والدعاء لهما جزاءً على تربيتهما.",
            sourceLinks = listOf(
                saadi(17, 24),
            )),
        Remembrance("tirmidhi_2320", quran = false,
            text = "«لَوْ كَانَتِ الدُّنْيَا تَعْدِلُ عِنْدَ اللَّهِ جَنَاحَ بَعُوضَةٍ مَا سَقَى كَافِرًا مِنْهَا شَرْبَةَ مَاءٍ».",
            reference = "سنن الترمذي 2320",
            title = "إذا فاتك شيء من الدنيا",
            deed = "إذا فاتك متاعٌ كنت ترجوه، فتذكّر قِصر الدنيا وقدّم عملًا ينفعك عند الله.",
            sourceUrl = "https://sunnah.com/tirmidhi:2320",
            sourceNote = "يضرب الحديث مثلًا لصِغر قدر الدنيا عند الله. حصول المرء على متاعها لا يدلّ وحده على منزلته عند الله.",
            sourceLinks = listOf(
                DhikrSourceLink("المباركفوري: تحفة الأحوذي", "https://ar.assabile.com/hadith/tirmidhi/2320"),
            )),
        Remembrance("al_baqara_262", quran = true,
            text = "",
            reference = "البقرة 262",
            title = "احفظ كرامة من يسألك",
            deed = "إن أعنت سائلًا، فاحفظ كرامته. وإن تعذّر العون، فأجبه بلطف.",
            sourceNote = "الردّ الكريم والعفو خيرٌ من صدقة يتبعها أذى مثل المنّ على من أخذها. الرقم في رابط التفسير 263.",
            sourceLinks = listOf(
                saadi(2, 263),
            )),
    )

    /** Space the two source types evenly across the cycle while preserving order within each type. */
    val ALL: List<Remembrance> = buildList {
        addAll(originalReadings)
        addAll(ReportAdvice.readings())
        addAll(TrialAdvice.readings)
        addAll(EverydayDhikrAdvice.readings)
    }.let { readings ->
        val (verses, others) = readings.partition { it.quran }
        val verse = verses.iterator()
        val other = others.iterator()
        List(readings.size) { i ->
            if ((i + 1) * verses.size / readings.size > i * verses.size / readings.size) verse.next()
            else other.next()
        }
    }

    fun forDay(epochDay: Long): Remembrance = ALL[epochDay.mod(ALL.size.toLong()).toInt()]

    fun forId(id: String): Remembrance? {
        if (id == tirmidhi2307.id) return tirmidhi2307
        // Older «استثمر وقتك» notifications use the previous passage id for this advice.
        val readingId = if (id == "surah_asr") "an_najm_38" else id
        return ALL.find { it.id == readingId }
    }

    /** Date-only notifications used the first 28 slots, with the Tirmidhi report in the first slot. */
    fun forOriginalDay(epochDay: Long): Remembrance {
        val index = epochDay.mod(28)
        return if (index == 0) tirmidhi2307 else originalReadings[index]
    }
}
