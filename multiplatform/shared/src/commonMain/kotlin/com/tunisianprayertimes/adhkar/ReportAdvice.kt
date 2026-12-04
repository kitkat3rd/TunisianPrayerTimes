package com.tunisianprayertimes.adhkar

import com.tunisianprayertimes.adhkar.DeathRemembranceTexts.Remembrance

// The 436 readings from the Arabic advice report, with its stable card IDs.
// Quran excerpts use the bundled Qaloun index, mushaf word conversion and waqf signs.
internal object ReportAdvice {
    fun readings(): List<Remembrance> = buildList {
        addA008()
        addA330()
        addC049()
        addC073()
        addC097()
        addC121()
        addC145()
        addC169()
        addC193()
        addC217()
        addC241()
        addC265()
        addC289()
        addC313()
        addC337()
        addC361()
        addC385()
        addC409()
        addC433()
    }

    private fun MutableList<Remembrance>.addA008() {
        add(Remembrance(
            id = "A008", quran = false,
            title = "لا تجعل الدنيا أكبر همّك",
            deed = "متاع الدنيا قليل عند الله، ومهما جمعت منه فستتركه يومًا. أمّا الخير الذي تعمله لله فيبقى لك أجره في الآخرة.",
            text = "لو كانت الدنيا تعدل عند الله جناح بعوضة، ما سقى كافرًا منها شربة ماء.",
            reference = "جامع الترمذي، 2320 · قال الترمذي: صحيح غريب من هذا الوجه",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/35565",
            sourceNote = "أورد الترمذي الحديث في أبواب الزهد، في باب «ما جاء في هوان الدنيا على الله عز وجل». وشرح عليّ القاري أن جناح البعوضة مثلٌ يبيّن ضآلة متاع الدنيا. وتذكر موسوعة الأحاديث النبوية أن المسلم يستفيد من دنياه بما يقدّمه لآخرته.",
            sourceLinks = listOf(
                DhikrSourceLink("باب الحديث عند الترمذي", "https://diwanalsunnah.com/ar/hadith/tirmidhi/2242"),
                DhikrSourceLink("مرقاة المفاتيح، شرح الحديث 5177", "https://www.islamweb.net/ar/library/content/79/10296/كتاب-الرقاق"),
                DhikrSourceLink("شرح موسوعة الأحاديث النبوية", "https://hadeethenc.com/ar/browse/hadith/3695"),
            ),
        ))
        add(Remembrance(
            id = "A044", quran = false,
            title = "احذر النميمة",
            deed = "إذا سمعت صديقًا يتكلّم عن صاحبه في ساعة غضب، فلا تذهب إلى الآخر لتقول له «أتدري ماذا قال عنك؟». قد تنقل كلامه كما قاله تمامًا وتكون قد أفسدت بينهما.",
            text = "لا يدخل الجنة نمّام.",
            reference = "صحيح مسلم، 105",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/8c6iiGij/osoul",
            sourceNote = "روى حذيفة هذا الحديث حين بلغه أن رجلًا ينقل الكلام بين الناس. ومن أمثلة النميمة التي يذكرها النووي في «الأذكار» أن يخبر شخصٌ آخر بما قيل فيه مما يكره أن يسمعه. والخطر هنا أن تزرع العداوة بنقل الكلام، ولو نقلته بدقة. ويفرّق العلماء بين ذلك وبين إخبار من يستطيع أن يدفع ضررًا حقيقيًا.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 105 وشرح الحديث", "https://dorar.net/hadith/sharh/3224"),
                DhikrSourceLink("النووي، الأذكار، باب النميمة", "https://www.ibnalarabi.com/books/nawawi-athkar.php?id=25"),
                DhikrSourceLink("شرح ابن عثيمين لحديث «لا يدخل الجنة قتّات»", "https://www.alathar.net/home/esound/index.php?coid=32178&op=codevi"),
            ),
        ))
        add(Remembrance(
            id = "A060", quran = false,
            title = "لا تؤذِ جارك",
            deed = "قد توقظ جارك بصوت التلفاز أو تسدّ مدخل بيته بسيارتك من غير أن تنتبه. راعِ راحته قبل أن يضطر إلى الشكوى، وإذا آذيته فاعتذر وأصلح ما حصل.",
            text = "من كان يؤمن بالله واليوم الآخر فلا يؤذِ جاره.",
            reference = "صحيح البخاري، 6018",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?BookID=1&mainId=9337",
            sourceNote = "جمع النبي ﷺ في هذا الحديث بين كفّ الأذى عن الجار وإكرام الضيف وحفظ اللسان، وربطها بالإيمان بالله واليوم الآخر. ويشرح أهل العلم أن من حسن الجوار أن يسلم جارك من أذاك وأن تعامله بلطف. خفض الصوت وترك المدخل مفتوحًا مثالان من الحياة اليومية.",
            sourceLinks = listOf(
                DhikrSourceLink("الحديث كاملًا في صحيح البخاري", "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?BookID=1&mainId=9337"),
                DhikrSourceLink("شرح الحديث في الدرر السنية", "https://dorar.net/hadith/sharh/76712"),
            ),
        ))
        add(Remembrance(
            id = "A137", quran = false,
            title = "اتّقِ النار بصدقة",
            deed = "إذا كان عندك طعام أو مال تستطيع أن تتصدّق منه، فأعطِ ولو قليلًا. فقد علّمنا النبي ﷺ أن الصدقة ولو بنصف تمرة قد تكون سببًا في الوقاية من النار.",
            text = "اتقوا النار ولو بشقّ تمرة.",
            reference = "صحيح البخاري، 1417",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=2312",
            sourceNote = "ذكر النبي ﷺ نصف التمرة مثالًا على صدقة صغيرة يقدر عليها من يملك القليل. وفي رواية أطول، يذكر عديّ بن حاتم يوم يقف الإنسان بين يدي الله ثم يروي هذه الوصية. فهي تدعونا إلى أن نقدّم لآخرتنا ما نستطيعه اليوم.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية عديّ وشرحها في الدرر السنية", "https://dorar.net/hadith/sharh/7599"),
            ),
        ))
        add(Remembrance(
            id = "A030", quran = false,
            title = "لا تغضب",
            deed = "إذا أغضبك أحد، فقد تخطر ببالك كلمة تجرحه. من القوة أن تمسك عن قولها، ثم تشرح ما أزعجك حين تهدأ.",
            text = "ليس الشديد بالصُّرَعة، إنما الشديد الذي يملك نفسه عند الغضب.",
            reference = "صحيح البخاري، 6114",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=9475",
            sourceNote = "الصُّرَعة هو من يغلب الناس في المصارعة. يبيّن القسطلاني أن النبي ﷺ وجّه انتباهنا إلى قوة نحتاجها حين نغضب، وهي أن نملك أنفسنا ونختار كيف نتصرف.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح القسطلاني في إرشاد الساري", "https://bukhari-pedia.net/book/ershad_sary/9215"),
            ),
        ))
        add(Remembrance(
            id = "A004", quran = true,
            title = "ادعُ لوالديك",
            deed = "عامل أمك وأباك برفق، وتذكّر فضلهما عليك وكيف اعتنيا بك. اسأل الله أن يرحمهما.",
            text = "",
            reference = "سورة الإسراء، الآية 24 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceNote = "يشرح السعدي أن الله يدعوك إلى أن تتواضع لوالديك رحمةً بهما، وأن تسأله أن يرحمهما في حياتهما وبعد وفاتهما، جزاء ما قدّماه لك وأنت صغير.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي، سورة الإسراء، الآية 24", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya24.html"),
            ),
        ))
        add(Remembrance(
            id = "A052", quran = false,
            title = "أكرم جارك",
            deed = "إذا طبخت لأهلك، فزِد قليلًا وأرسل إلى جارك طبقًا مما تأكلون. حتى الطعام البسيط هدية تُشعره بأنك تذكّرته.",
            text = "يا أبا ذر، إذا طبخت مرقةً فأكثر ماءها وتعاهد جيرانك.",
            reference = "صحيح مسلم، 2625",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=19570",
            sourceNote = "أي تفقّد جيرانك وأعطهم من طعامك. وفي رواية أخرى عند مسلم أوصى النبي ﷺ أبا ذر أن يختار أهل بيت من جيرانه ويعطيهم من المرق. هكذا يستطيع المرء أن يُكرم جاره بشيء من طعام بيته.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية أبي ذر في صحيح مسلم وشرحها", "https://dorar.net/hadith/sharh/17588"),
            ),
        ))
        add(Remembrance(
            id = "A111", quran = true,
            title = "تصدّق سرًّا",
            deed = "أعطِ المحتاج على انفراد حتى لا تُحرجه أمام الناس. يكفيك أن الله يعلم بما أعطيت.",
            text = "",
            reference = "سورة البقرة، الآية 270 · العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "تثني الآية على الصدقة إذا ظهرت، وتبيّن أن إخفاءها عند إعطائها للفقير خير للمتصدّق. ويشرح ابن كثير أن إخفاءها يساعد الإنسان على أن يقصد بعطائه رضا الله وحده.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن كثير للآية", "https://quran.ksu.edu.sa/tafseer/katheer/sura2-aya271.html"),
            ),
        ))
        add(Remembrance(
            id = "A251", quran = false,
            title = "اقبل الحقّ ممن خالفك",
            deed = "إذا اختلفت مع أحد، فاستمع إليه وأنت تريد أن تعرف الصواب. وإن وجدتَ أنه على حقّ، فقل له ببساطة «معك حقّ».",
            text = "ما ناظرت أحدًا فأحببت أن يخطئ.",
            reference = "ابن عساكر، تاريخ دمشق، ج 51، ص 384",
            attribution = "من كلام الإمام الشافعي",
            sourceUrl = "https://ablibrary.net/book_content/b/6341/384",
            sourceNote = "كان يتحدّث عن مناقشة من يخالفه في مسألة. وينقل ابن عساكر عنه في الصفحة نفسها أنه كان يقصد بنقاشه النصح. فمن أدب الخلاف أن تحبّ لصاحبك أن يصل إلى الصواب، وأن تقبله أنت أيضًا إذا جاء على لسانه.",
            sourceLinks = listOf(
                DhikrSourceLink("سياق قول الشافعي في تاريخ دمشق", "https://ablibrary.net/book_content/b/6341/384"),
            ),
        ))
        add(Remembrance(
            id = "A005", quran = false,
            title = "اشكر الله في الفرح واصبر في الشدّة",
            deed = "إذا سمعت خبرًا يسعدك فاحمد الله عليه. وإذا جاءك ما يؤلمك فاسأله أن يعينك على الصبر. في الشكر والصبر أجر.",
            text = "إن أصابته سرّاء شكر فكان خيرًا له، وإن أصابته ضرّاء صبر فكان خيرًا له.",
            reference = "صحيح مسلم، 2999",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=20542",
            sourceNote = "جعل الحديث الخير للمؤمن في شكره عند السراء وصبره عند الضراء.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث", "https://hadeethenc.com/ar/browse/hadith/3298"),
                DhikrSourceLink("شرح النووي على مسلم", "https://www.islamweb.net/ar/library/content/53/8578/%D8%A8%D8%A7%D8%A8-%D8%A7%D9%84%D9%85%D8%A4%D9%85%D9%86-%D8%A3%D9%85%D8%B1%D9%87-%D9%83%D9%84%D9%87-%D8%AE%D9%8A%D8%B1"),
            ),
        ))
        add(Remembrance(
            id = "A003", quran = false,
            title = "صلِّ في وقتها",
            deed = "إذا خطّطت ليومك، فانظر متى تصلّي بين مواعيدك. فالصلاة في وقتها من أحبّ الأعمال إلى الله.",
            text = "الصلاة على وقتها.",
            reference = "صحيح البخاري، 527",
            attribution = "من جواب النبي ﷺ عن أحبّ العمل إلى الله",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=901",
            sourceNote = "سأل ابن مسعود النبي ﷺ أيّ العمل أحبّ إلى الله، فكان أوّل ما ذكره الصلاة على وقتها. ترتيب المواعيد حول الصلاة مثال عملي على حفظ وقتها.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/h/FUHanqD0"),
            ),
        ))
        add(Remembrance(
            id = "A072", quran = false,
            title = "احذر الغيبة",
            deed = "قد يكون ما تقوله صحيحًا، ومع ذلك يكون غيبة. إذا بدأ الحديث عن شخص غائب بما يكره، فغيّر الموضوع.",
            text = "ذِكْرُك أخاك بما يكره.",
            reference = "صحيح مسلم، 2589",
            attribution = "من جواب النبي ﷺ حين سُئل عن الغيبة",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=2&mainId=19451",
            sourceNote = "سأل النبي ﷺ أصحابه عن الغيبة، ثم بيّن أن ذكر ما يكرهه المرء غيبة إن كان فيه، وأن نسبة ما ليس فيه إليه بهتان.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/152285"),
            ),
        ))
        add(Remembrance(
            id = "A022", quran = false,
            title = "صِلْ من قطعك",
            deed = "إذا طال الانقطاع بينك وبين قريبك، فبادر بالسلام واسأل عن حاله. صلة الرحم تشمل القريب الذي لا يسأل عنك.",
            text = "ليس الواصل بالمكافئ، ولكن الواصل الذي إذا قطعت رحمه وصلها.",
            reference = "صحيح البخاري، 5991",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3854",
            sourceNote = "المكافئ يردّ الزيارة بزيارة والإحسان بإحسان. ويبيّن الحديث فضل من يبدأ بالصلة حتى حين ينقطع عنه قريبه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/3854"),
            ),
        ))
        add(Remembrance(
            id = "A023", quran = false,
            title = "الزم الصدق",
            deed = "إذا أخطأت وسُئلت عمّا حدث، فقل ما حدث كما هو. كلّ مرة تختار فيها الصدق تعوّد نفسك عليه.",
            text = "عليكم بالصدق، فإن الصدق يهدي إلى البر، وإن البر يهدي إلى الجنة.",
            reference = "صحيح مسلم، 2607",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=19507",
            sourceNote = "يربط الحديث بين الصدق المتكرر وحسن العمل. ويدخل فيه الصدق في الأمور اليومية، مثل أن تذكر سبب تأخّرك كما هو.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/10210"),
            ),
        ))
        add(Remembrance(
            id = "A007", quran = true,
            title = "رُدّ الأمانة إلى أهلها",
            deed = "إذا ترك أحد عندك مالًا أو متاعًا لتحفظه، فاعتنِ به. وحين يحين موعد ردّه، أعده إليه كاملًا.",
            text = "",
            reference = "من سورة النساء، الآية 57 · العدّ المدني الأخير، رواية قالون",
            attribution = "من قول الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceNote = "يشرح السعدي أن أداء الأمانة يشمل حفظها وردّها كاملة إلى صاحبها. والمال الذي يتركه شخص عندك مثال قريب لهذا المعنى.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya58.html"),
            ),
        ))
        add(Remembrance(
            id = "A031", quran = false,
            title = "أحسن إلى أهلك",
            deed = "تظهر أخلاقك في طريقة كلامك مع أهلك، خصوصًا حين تكون متعبًا. استمع إليهم، وإذا اختلفتم فاختر كلامًا يحفظ الودّ.",
            text = "خيركم خيركم لأهله، وأنا خيركم لأهلي.",
            reference = "سنن الترمذي، 3895",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/8dDDbW7s/osoul",
            sourceNote = "تروي عائشة رضي الله عنها هذا الحديث في حسن معاملة الأهل. ومن أقرب صوره حسن الكلام مع الزوج أو الزوجة في البيت.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/73284"),
            ),
        ))
        add(Remembrance(
            id = "A025", quran = false,
            title = "سدّد دَينك في موعده",
            deed = "إذا حلّ موعد الدَّين وكنت قادرًا على سداده، فأعطِ صاحبه حقّه. لا تتركه يطلب ماله منك مرّة بعد مرّة.",
            text = "مَطْلُ الغنيِّ ظلمٌ.",
            reference = "صحيح البخاري، 2400",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/14928",
            sourceNote = "المطل هو التسويف في أداء الحقّ. والكلام هنا عن شخص يستطيع دفع الدَّين وقد حلّ موعده، ثم يؤخّره.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/14928"),
            ),
        ))
        add(Remembrance(
            id = "A279", quran = false,
            title = "تُب إلى الله",
            deed = "إذا أذنبت، فاترك الذنب واسأل الله أن يغفر لك، واعزم على ألّا تعود إليه. وإن كان لأحد حقّ عندك فردّه إليه.",
            text = "يا أيها الناس، توبوا إلى الله، فإني أتوب في اليوم إليه مئة مرة.",
            reference = "صحيح مسلم، 2702",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/25512",
            sourceNote = "يحثّ النبي ﷺ الناس على التوبة ويذكر كثرة توبته في اليوم. فالتوبة عمل يتجدّد في حياة المسلم.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/25512"),
            ),
        ))
        add(Remembrance(
            id = "A201", quran = false,
            title = "لا تغشّ",
            deed = "إذا بعت شيئًا تعرف فيه عيبًا، فأخبر به المشتري قبل أن يدفع. من حقّه أن يعرف ما يشتريه.",
            text = "من غشّ فليس منّي.",
            reference = "صحيح مسلم، 102",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/hEpfHgMC/osoul",
            sourceNote = "وجد النبي ﷺ بللًا داخل طعام معروض للبيع، ووجّه البائع إلى أن يُظهره للناس. لذلك تتناول البطاقة إخفاء عيب يعرفه البائع.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/66132?note=1"),
            ),
        ))
        add(Remembrance(
            id = "A034", quran = false,
            title = "ادعُ لأخيك بظهر الغيب",
            deed = "إذا تذكّرت صديقًا مريضًا أو قريبًا مهمومًا، فادعُ له ولو لم يسمعك. فإذا دعوت لأخيك بخير، أمّن المَلَك ودعا لك بمثله.",
            text = "دعوة المرء المسلم لأخيه بظهر الغيب مستجابة، عند رأسه مَلَكٌ موكّل، كلما دعا لأخيه بخير، قال المَلَك الموكّل به: آمين، ولك بمثل.",
            reference = "صحيح مسلم، 2733",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3219",
            sourceNote = "بظهر الغيب أي في غياب من تدعو له. المثال يذكّر بالدعاء لشخص بعينه بما يحتاجه من شفاء أو فرج.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/3219"),
            ),
        ))
        add(Remembrance(
            id = "A175", quran = false,
            title = "ابتسم في وجه أخيك",
            deed = "حين تلقى أخاك، سلّم عليه وابتسم له. هذه الابتسامة التي تفرحه تُكتب لك صدقة.",
            text = "تبسُّمك في وجه أخيك لك صدقة.",
            reference = "سنن الترمذي، 1956 · قال الترمذي «حسن غريب»",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=99665",
            sourceNote = "ذكر النبي ﷺ لأبي ذر أعمالًا يومية فيها أجر الصدقة، ومنها أن تستقبل أخاك بابتسامة. فالمقصود إحسانك إلى من تلقاه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/35764"),
            ),
        ))
        add(Remembrance(
            id = "A001", quran = false,
            title = "أخلص نيّتك لله",
            deed = "حين تساعد أحدًا، اقصد بمساعدتك رضا الله. وإن مرّ إحسانك من غير أن يراه الناس، فالله يعلم ما نويت.",
            text = "إنما الأعمال بالنيات، وإنما لكل امرئ ما نوى.",
            reference = "صحيح البخاري، 1",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/4560?note=1",
            sourceNote = "ضرب النبي ﷺ في الحديث مثلًا بالهجرة. قد يقوم إنسانان بالفعل نفسه ويختلف أجرهما لاختلاف ما يقصده كلّ منهما.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/4560?note=1"),
            ),
        ))
        add(Remembrance(
            id = "A110", quran = true,
            title = "لا تسخر من أحد",
            deed = "قد تضحك المجموعة من تقليد لهجة شخص أو طريقة مشيه، ويخرج هو مجروحًا. اترك هذا المزاح، فقد يكون من تسخر منه خيرًا منك.",
            text = "",
            reference = "من سورة الحجرات، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceNote = "يدخل في السخرية الكلام والإشارة والفعل الذي يُقصد به تحقير إنسان. وتذكّر الآية بأن من وقع عليه الاستهزاء قد يكون خيرًا ممن استهزأ به.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya11.html"),
            ),
        ))
        add(Remembrance(
            id = "A230", quran = false,
            title = "اعفُ عمّن أساء إليك",
            deed = "إذا جرحك أحد بكلمة وقدرت أن تردّها، فاختر أن تعفو عنه. أخبر النبي ﷺ أن الله يزيد العبد بعفوه عزًّا.",
            text = "وما زاد الله عبدًا بعفوٍ إلا عزًّا.",
            reference = "صحيح مسلم، 2588",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=2&mainId=19449",
            sourceNote = "يبيّن الحديث فضل من يترك الانتصار لنفسه ويعفو عمّن أساء إليه. والكلمة الجارحة مثال على موقف يستطيع فيه الإنسان أن يختار العفو.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/5512"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addA330() {
        add(Remembrance(
            id = "A330", quran = false,
            title = "اشكر من أحسن إليك",
            deed = "إذا وقف أحد معك في وقت صعب، فقل له كم نفعك ما فعله. حتى المعروف الذي اعتدتَه من أهل بيتك يستحق كلمة شكر.",
            text = "لا يشكر الله من لا يشكر الناس.",
            reference = "سنن أبي داود، 4811 · صحّحه الألباني",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/8F0PComX/osoul",
            sourceNote = "يربط الحديث بين شكر الله والاعتراف بإحسان الناس. ومن الشكر أن تذكر لمن أعانك ما قدّمت يداه من خير.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/30005"),
            ),
        ))
        add(Remembrance(
            id = "A165", quran = true,
            title = "أمهل من عجز عن السداد",
            deed = "إذا أقرضت شخصًا وحلّ الموعد وهو عاجز عن السداد، فأمهله حتى تتيسّر حاله. وإن سامحته في بعض الدَّين أو كلّه، فذلك خير لك.",
            text = "",
            reference = "سورة البقرة، الآية 279 · العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "يفرّق السعدي بين إمهال من لا يستطيع الوفاء، وهو حقّه، وبين التنازل عن بعض المال أو كلّه، وهو صدقة. ولذلك يبدأ النص بإعطاء المهلة.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya280.html"),
            ),
        ))
        add(Remembrance(
            id = "A331", quran = false,
            title = "ارفق بالحيوان",
            deed = "إذا رأيت حيوانًا عطشانًا، فضع له ماءً يشربه. فقد حكى النبي ﷺ عن رجل سقى كلبًا اشتدّ به العطش فغفر الله له.",
            text = "في كلّ كبدٍ رطبةٍ أجرٌ.",
            reference = "صحيح البخاري، 2363",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://bukhari-pedia.net/book/matn_bukhari/3691",
            sourceNote = "سأل الصحابة عن الأجر في الإحسان إلى البهائم بعدما سمعوا قصة الرجل الذي نزل البئر ليسقي كلبًا. فجاء جواب النبي ﷺ بهذه العبارة.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/h/A4YtDIoI/osoul"),
            ),
        ))
        add(Remembrance(
            id = "A253", quran = false,
            title = "اعدل بين أولادك",
            deed = "إذا أردت أن تهب أحد أولادك مالًا أو هديّة، فتذكّر حقّ إخوته في العدل. لا تخصّ واحدًا بالعطاء لمجرّد أنه أقرب إليك.",
            text = "فاتقوا الله واعدلوا بين أولادكم.",
            reference = "صحيح البخاري، 2587",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2398",
            sourceNote = "أراد والد النعمان بن بشير أن يُشهد النبي ﷺ على هبة لابنه. فسأله هل أعطى سائر أولاده مثلها. جاءت النصيحة في الهدايا التي يخصّ بها الوالد أحد أولاده.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/140807"),
            ),
        ))
        add(Remembrance(
            id = "A018", quran = true,
            title = "تأكّد قبل أن تنقل الخبر",
            deed = "إذا وصلتك رسالة تتّهم إنسانًا، فتأكّد من صحّتها قبل أن تنقلها أو تحكم عليه. قد تظلمه بخبرٍ لا أصل له.",
            text = "",
            reference = "من سورة الحجرات، الآية 6 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceNote = "تأمر الآية بالتثبّت عند مجيء الفاسق بخبر كي لا يقع الضرر على أبرياء. والرسالة التي لا تعرف مصدرها مثال على ضرر التسرّع في تصديق الأخبار.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya6.html"),
            ),
        ))
        add(Remembrance(
            id = "A146", quran = false,
            title = "داوم على الخير ولو قلّ",
            deed = "اختر عملًا صغيرًا تستطيع المواظبة عليه، مثل قراءة صفحة من القرآن كلّ يوم. من أحبّ الأعمال إلى الله ما تستمرّ عليه ولو كان قليلًا.",
            text = "أدومها وإن قلّ.",
            reference = "صحيح البخاري، 6465",
            attribution = "من جواب النبي ﷺ عن أحبّ الأعمال إلى الله",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=10019",
            sourceNote = "سُئل النبي ﷺ عن أحبّ الأعمال إلى الله، فذكر دوام العمل ووجّه إلى اختيار ما يطيقه الإنسان. وقراءة صفحة مثال على ذلك، وللقارئ أن يختار ما يناسبه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/10990"),
            ),
        ))
        add(Remembrance(
            id = "A197", quran = false,
            title = "أكثر من الدعاء في سجودك",
            deed = "وأنت ساجد، اسأل الله أن يغفر لك، وادعُه بما يشغل بالك. فأقرب ما تكون من ربّك وأنت ساجد.",
            text = "أقرب ما يكون العبد من ربّه وهو ساجد، فأكثروا الدعاء.",
            reference = "صحيح مسلم، 482",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?BookID=2&mainId=12842",
            sourceNote = "جمع الحديث بين بيان فضل السجود والحثّ على الدعاء فيه. وطلب المغفرة مثال، وللمصلّي أن يسأل الله ما يحتاجه من خير.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/86670"),
            ),
        ))
        add(Remembrance(
            id = "A161", quran = false,
            title = "لا تحسد أحدًا",
            deed = "إذا نال صاحبك شيئًا كنت تتمناه، فادعُ له بالبركة واسأل الله من فضله. تستطيع أن تتمنّى مثله لنفسك وتحبّ بقاءه له.",
            text = "لا تحاسدوا.",
            reference = "صحيح مسلم، 2564",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=19390",
            sourceNote = "ورد النهي عن الحسد ضمن وصايا تحفظ الأخوّة. والحسد أن يتمنّى الإنسان زوال نعمة غيره. أمّا أن يتمنّى مثلها لنفسه مع بقائها لصاحبها فهذه غبطة.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/17129"),
            ),
        ))
        add(Remembrance(
            id = "A113", quran = false,
            title = "غُضَّ بصرك",
            deed = "إذا وقع بصرك فجأة على ما لا يحلّ لك النظر إليه، فاصرفه. وإن ظهرت لك صورة كهذه على هاتفك، فتجاوزها.",
            text = "سألت رسول الله ﷺ عن نظر الفجاءة، فأمرني أن أصرف بصري.",
            reference = "صحيح مسلم، 2159",
            attribution = "قال جرير بن عبد الله رضي الله عنه",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=18291",
            sourceNote = "سأل جرير بن عبد الله عن النظر الذي يقع من غير قصد. وجاء جواب النبي ﷺ في الفعل الذي يملكه المرء بعد ذلك، وهو أن يصرف بصره.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/h/oRSPNBOd?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "A193", quran = false,
            title = "امنع صاحبك من الظلم",
            deed = "إذا ظلم صديقك أحدًا، فقل له بوضوح أين أخطأ، وساعده على ردّ الحقّ إلى صاحبه. هكذا تنفع صديقك وتنصر المظلوم.",
            text = "تحجزه أو تمنعه من الظلم، فإنّ ذلك نصره.",
            reference = "صحيح البخاري، 6952",
            attribution = "من جواب النبي ﷺ عن نصرة الظالم",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=10717",
            sourceNote = "لما أمر النبي ﷺ بنصرة الأخ، سأله رجل كيف ينصر أخاه إن كان هو الظالم. فبيّن أن منعه من الظلم هو النصرة التي يحتاجها.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/h/ujWgPpaU/osoul"),
            ),
        ))
        add(Remembrance(
            id = "A029", quran = false,
            title = "زُر المريض",
            deed = "إذا علمت أن قريبًا أو صديقًا مريض، فاسأله عن وقت يناسبه وزُره. اجلس معه بقدر ما يريحه، وادعُ له بالشفاء.",
            text = "أطعموا الجائع، وعودوا المريض، وفكّوا العاني.",
            reference = "صحيح البخاري، 5649",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/QOam1mzx/osoul",
            sourceNote = "معنى «عودوا المريض» زوروه. وجمع الحديث زيارة المريض وإطعام الجائع وفكّ الأسير، وهي أعمال يقصد فيها المسلم من يحتاج إلى عونه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/3495"),
            ),
        ))
        add(Remembrance(
            id = "A084", quran = false,
            title = "أوفِ بوعدك",
            deed = "قبل أن تعد أحدًا، فكّر هل تستطيع الوفاء. وإن وعدته فافعل ما قلت، وإذا منعك عذر فأخبره حتى لا يبقى ينتظرك.",
            text = "آية المنافق ثلاثٌ: إذا حدّث كذب، وإذا وعد أخلف، وإذا اؤتمن خان.",
            reference = "صحيح البخاري، 33",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/1uLmyyFW?osoul=1",
            sourceNote = "ذكر النبي ﷺ إخلاف الوعد بين خصال يُحذّر منها المسلم. والمقصود هنا أن يصدق المرء حين يعد، ويحرص على الوفاء بما التزم به.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/65123"),
            ),
        ))
        add(Remembrance(
            id = "A317", quran = false,
            title = "أزِل الأذى عن الطريق",
            deed = "إذا رأيت غصنًا يعترض الممرّ وقدرت على إبعاده، فأبعده حتى لا يتعثّر به أحد. هذا العمل البسيط صدقة.",
            text = "وتُميط الأذى عن الطريق صدقة.",
            reference = "صحيح مسلم، 1009",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/15013",
            sourceNote = "عدّد النبي ﷺ في الحديث أعمالًا يقدر الناس عليها في يومهم، ومنها إبعاد ما يضرّ المارّة. فالصدقة هنا منفعة تصل إلى من يسلك الطريق.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/15013"),
            ),
        ))
        add(Remembrance(
            id = "A043", quran = false,
            title = "استعن بالله وابدأ",
            deed = "إذا كان أمامك أمر ينفعك، فاسأل الله العون وابدأ بما تقدر عليه. إن أردت تعلّم القرآن مثلًا، فحدّد وقتًا وابدأ بآية.",
            text = "احرص على ما ينفعك، واستعن بالله ولا تعجز.",
            reference = "صحيح مسلم، 2664",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/el0Ii87K?osoul=1",
            sourceNote = "يجمع الحديث بين اختيار ما ينفع، وبذل الجهد فيه، والاستعانة بالله. وتعلّم القرآن مثال على عمل يبدأ بخطوة يقدر عليها صاحبه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://dorar.net/hadith/sharh/139097"),
            ),
        ))
        add(Remembrance(
            id = "A284", quran = true,
            title = "أصلح بين المتخاصمين",
            deed = "إذا اختلف اثنان وأردت الإصلاح، فاسمع لكلّ واحد منهما. ساعدهما على حلّ يحفظ حقّهما، وتجنّب تكرار الكلمات التي تزيد الخصام.",
            text = "",
            reference = "سورة الحجرات، الآية 10 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceNote = "تأتي الآية بعد الأمر بالإصلاح بالعدل بين المؤمنين إذا اقتتلوا. ومن الأخذ بهذا المعنى في حياتنا أن نسعى في الصلح ونراعي حقّ كلّ طرف.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://quran.com/ar/al-hujurat/10/tafsirs/ar-tafseer-al-saddi"),
            ),
        ))
        add(Remembrance(
            id = "A038", quran = false,
            title = "اكفل يتيمًا",
            deed = "إن استطعت كفالة يتيم، فتعهّد ما يحتاجه من نفقة ورعاية. وإن قدرت على بعض ذلك، فشارك في طعامه أو دراسته وتفقّد حاجته.",
            text = "أنا وكافل اليتيم في الجنّة هكذا.",
            reference = "صحيح البخاري، 6005",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/OHovrgGN/osoul",
            sourceNote = "أشار النبي ﷺ بالسبابة والوسطى ليبيّن قرب كافل اليتيم منه في الجنة. والكافل هو من يقوم على شؤون اليتيم ويرعاه.",
            sourceLinks = listOf(
                DhikrSourceLink("اقرأ النص في سياقه", "https://hadeethenc.com/ar/browse/hadith/66269"),
            ),
        ))
        add(Remembrance(
            id = "C041", quran = false,
            title = "قل خيرًا أو اصمت",
            deed = "قبل أن تضيف تعليقًا إلى حديث بين الناس، اسأل نفسك ما الخير الذي سيأتي منه. إن كان سيجرح أحدًا أو يزيد خصامًا، فدعه.",
            text = "فليقل خيرًا أو ليصمت",
            reference = "صحيح البخاري 6018",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5559",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/mDZKhLdR/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C042", quran = false,
            title = "أخبر أخاك أنك تحبّه",
            deed = "قد يعلم صاحبك أنك تقدّره، ويسعده مع ذلك أن يسمع منك «إنّي أحبّك في الله». قلها له حين تعنيها.",
            text = "إذا أحبّ الرجل أخاه فليخبره أنّه يحبّه.",
            reference = "سنن أبي داود، 5124",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/F5Ir2aKY/osoul",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الأصحاب", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C043", quran = true,
            title = "لا تفتّش في خصوصيات الناس",
            deed = "قد يترك أخوك هاتفه مفتوحًا أمامك. اترك رسائله لصاحبها، فخصوصيته أمانة حتى لو سهل عليك الاطلاع عليها.",
            text = "",
            reference = "سورة الحجرات، الآية 12 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحجرات 12", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya12.html"),
            ),
        ))
        add(Remembrance(
            id = "C044", quran = true,
            title = "تصدّق مما ترضاه لنفسك",
            deed = "الثوب الذي لم يعد يناسبك قد ينفع غيرك. اغسله وأصلح ما فيه، واختر لصدقتك شيئًا ترضى أن يُقدَّم إليك.",
            text = "",
            reference = "سورة البقرة، الآية 266 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 267", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya267.html"),
            ),
        ))
        add(Remembrance(
            id = "C045", quran = true,
            title = "استخدم مكانتك لنفع غيرك",
            deed = "قد تعرف من يستطيع النظر في طلب شخص لا يعرف إلى من يتوجّه. أوصله إليه من غير أن تأخذ له حقّ غيره.",
            text = "",
            reference = "سورة النساء، الآية 84 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 85", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya85.html"),
            ),
        ))
        add(Remembrance(
            id = "C046", quran = true,
            title = "لا تُصرّ على ذنب تعرفه",
            deed = "إذا رجعت إلى ذنب تبت منه، فجدّد توبتك. وإن عرفت ما يجرّك إليه، فابتعد عنه بدل أن تألفه.",
            text = "",
            reference = "سورة آل عمران، الآية 135 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 135", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya135.html"),
            ),
        ))
        add(Remembrance(
            id = "C047", quran = false,
            title = "انصح من استشارك بصدق",
            deed = "إذا سألك صديق عن عملٍ تعرفه، فاذكر له ما ينفعه أن يعرف، حتى لو كان رأيك يخالف ما يحبّ أن يسمع. وإن جهلت الأمر فقل له ذلك.",
            text = "المستشار مؤتمن.",
            reference = "سنن أبي داود، 5128",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/LwMIpuXp/osoul",
        ))
        add(Remembrance(
            id = "C048", quran = true,
            title = "كلّم والديك بلطف",
            deed = "إذا أعادت أمّك سؤالًا أجبت عنه، فأجبها كأنّك تسمعه أول مرّة. وأمهل أباك حتى يتمّ كلامه، ولو عرفت ما سيقول.",
            text = "",
            reference = "سورة الإسراء، الآية 23 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 23", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya23.html"),
                DhikrSourceLink("موسوعة الأخلاق · آداب برّ الوالدين", "https://books.islam-db.com/book/%D9%85%D9%88%D8%B3%D9%88%D8%B9%D9%87_%D8%A7%D9%84%D8%A7%D8%AE%D9%84%D8%A7%D9%82_%D8%A7%D9%84%D8%AE%D8%B1%D8%A7%D8%B2/343"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC049() {
        add(Remembrance(
            id = "C049", quran = true,
            title = "ماذا قدّمت لآخرتك؟",
            deed = "تتذكّر ما أنجزت في دراستك وعملك. واسأل نفسك أيضًا عمّا قدّمته للقاء الله، من حقّ أديته أو معروف صنعته في الخفاء.",
            text = "",
            reference = "سورة الحشر، الآية 18 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/59/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحشر 18", "https://quran.ksu.edu.sa/tafseer/saadi/sura59-aya18.html"),
                DhikrSourceLink("رقائق القرآن · للاستزادة في استحضار الآخرة", "https://ketabonline.com/ar/books/45059"),
            ),
        ))
        add(Remembrance(
            id = "C050", quran = true,
            title = "تعلّم كيف تتوضّأ",
            deed = "اقرأ صفة الوضوء وتعلّمها ممن يحسنها. اعتنِ بوصول الماء إلى مواضعه، فالوضوء استعداد للصلاة.",
            text = "",
            reference = "سورة المائدة، الآية 7 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 6", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya6.html"),
            ),
        ))
        add(Remembrance(
            id = "C051", quran = true,
            title = "استعن بالله في شؤونك",
            deed = "نستعين بالله في صلاتنا وفي أعمالنا الصغيرة والكبيرة. حين تقول في الفاتحة «وإيّاك نستعين»، تذكّر حاجتك إلى عونه في يومك.",
            text = "",
            reference = "سورة الفاتحة، الآية 4 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/1/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الفاتحة 5", "https://quran.ksu.edu.sa/tafseer/saadi/sura1-aya5.html"),
            ),
        ))
        add(Remembrance(
            id = "C052", quran = true,
            title = "ستلقى الله وحدك",
            deed = "قد يدفعك رضا الناس إلى قرار تعلم أنه خطأ. تذكّر أنك ستلقى الله وحدك، ولو أيّدك اليوم كلّ من حولك.",
            text = "",
            reference = "سورة مريم، الآية 96 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/19/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · مريم 95", "https://quran.ksu.edu.sa/tafseer/saadi/sura19-aya95.html"),
                DhikrSourceLink("رقائق القرآن · للاستزادة في استحضار الآخرة", "https://ketabonline.com/ar/books/45059"),
            ),
        ))
        add(Remembrance(
            id = "C053", quran = true,
            title = "اسأل أهل العلم عمّا تجهل",
            deed = "قد تنتشر بين الناس أجوبة مختلفة في مسألة تخصّ عبادتك. صف حالك لمن تثق بعلمه، وخذ الوقت الكافي لتفهم الجواب.",
            text = "",
            reference = "سورة النحل، الآية 43 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceNote = "كان السؤال في سياق بيان أن الرسل كانوا من البشر. ويستدلّ المفسّرون بعموم الأمر على رجوع من يجهل إلى أهل العلم.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 43", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya43.html"),
            ),
        ))
        add(Remembrance(
            id = "C054", quran = false,
            title = "لا تترك الثالث خارج الحديث",
            deed = "إذا كنتم ثلاثة فلا تختصّ أحد صاحبيك بهمس يستبعد الآخر. أشركه في الكلام حتى لا يحزن أو يظنّ أنكما تتحدّثان عنه.",
            text = "إذا كنتم ثلاثة فلا يتناجى اثنان دون صاحبهما فإن ذلك يحزنه",
            reference = "صحيح مسلم 2184",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4054",
        ))
        add(Remembrance(
            id = "C055", quran = false,
            title = "غطِّ فمك عند التثاؤب",
            deed = "من هدي النبي ﷺ أن يضع المتثائب يده على فمه. علّم الصغار هذا الأدب اليسير بالقدوة.",
            text = "إذا تثاءب أحدكم فليمسك بيده على فيه",
            reference = "صحيح مسلم 2995",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/5311",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/152289"),
            ),
        ))
        add(Remembrance(
            id = "C056", quran = true,
            title = "أحسن الظنّ بأخيك",
            deed = "قد تسلّم على صاحبك فيمضي لأنه لم يسمعك. لا تجعل موقفًا يحتمل أكثر من معنى دليلًا على أنه تعمّد إهانتك.",
            text = "",
            reference = "سورة الحجرات، الآية 12 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحجرات 12", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya12.html"),
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الأصحاب", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C057", quran = true,
            title = "تصدّق بشيء تحبّه",
            deed = "قد يكون أحبّ ثوب إليك هو أنسب ما عندك لشخص يحتاج إليه. من البرّ أن تهبه له وأنت ما زلت تحبّه لنفسك.",
            text = "",
            reference = "سورة آل عمران، الآيتان 91–92 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 92", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya92.html"),
            ),
        ))
        add(Remembrance(
            id = "C058", quran = true,
            title = "احكم بين الناس بعدل",
            deed = "إذا احتكم إليك اثنان فاسمع من كليهما. قرب أحدهما منك لا يعطيه حقًّا زائدًا في الحكم.",
            text = "",
            reference = "سورة النساء، الآية 57 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 58", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya58.html"),
            ),
        ))
        add(Remembrance(
            id = "C059", quran = true,
            title = "أتبع السيّئة بحسنة",
            deed = "إذا ندمت على سيّئة، فتب إلى الله وأتبعها بعمل صالح. وإن جرحت إنسانًا، فليكن من خيرك أن تعتذر له وتصلح ما أفسدت.",
            text = "",
            reference = "سورة هود، الآية 114 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/11/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · هود 114", "https://quran.ksu.edu.sa/tafseer/saadi/sura11-aya114.html"),
            ),
        ))
        add(Remembrance(
            id = "C060", quran = false,
            title = "امشِ إلى الصلاة بسكينة",
            deed = "حتى لو سمعت الإقامة، اتجه إلى الصلاة بهدوء. صلِّ مع الإمام ما أدركت ثم أتمّ ما فاتك.",
            text = "فما أدركتم فصلوا وما فاتكم فأتموا",
            reference = "صحيح البخاري 636",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/65744",
            sourceNote = "يذكر الحديث حال سماع الإقامة تحديدًا. فالحثّ على إدراك الجماعة يجتمع مع أمره ﷺ بالسكينة.",
        ))
        add(Remembrance(
            id = "C061", quran = true,
            title = "صاحِب والديك بالمعروف",
            deed = "إن طلب منك والداك معصية، فامتنع عنها بأدب. واصل زيارتهما وخدمتهما وحسن الكلام معهما.",
            text = "",
            reference = "سورة لقمان، الآية 14 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/31/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · لقمان 15", "https://quran.ksu.edu.sa/tafseer/saadi/sura31-aya15.html"),
            ),
        ))
        add(Remembrance(
            id = "C062", quran = true,
            title = "الفوز أن تنجو من النار وتدخل الجنّة",
            deed = "قد يسبقك غيرك إلى مال أو منصب كنت تتمناه. تذكّر الفوز الذي سمّاه الله في كتابه، واسعَ إلى ما يقرّبك من الجنّة.",
            text = "",
            reference = "سورة آل عمران، الآية 185 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 185", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya185.html"),
            ),
        ))
        add(Remembrance(
            id = "C063", quran = true,
            title = "اعرف رخصة التيمّم",
            deed = "قد يحول مرض أو فقد الماء دون الوضوء. تعلّم متى وكيف تتيمّم حتى تؤدّي صلاتك على قدر استطاعتك.",
            text = "",
            reference = "سورة المائدة، الآية 7 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 6", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya6.html"),
            ),
        ))
        add(Remembrance(
            id = "C064", quran = true,
            title = "اسأل الله الهداية",
            deed = "حين تقرأ الفاتحة في صلاتك، تذكّر حاجتك إلى أن يدلّك الله على الصواب ويعينك على اتّباعه. هذا ما تسأله بقولك «اهدنا الصراط المستقيم».",
            text = "",
            reference = "سورة الفاتحة، الآية 5 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/1/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الفاتحة 6", "https://quran.ksu.edu.sa/tafseer/saadi/sura1-aya6.html"),
            ),
        ))
        add(Remembrance(
            id = "C065", quran = false,
            title = "لا تخسر حسناتك بظلم الناس",
            deed = "قد يأتي الإنسان يوم القيامة بصلاة وصيام، ثم يُعطى من حسناته لمن شتمه أو أخذ ماله. إن كان لأحد عندك حقّ، فرُدّه إليه.",
            text = "فيُعطى هذا من حسناته، وهذا من حسناته.",
            reference = "صحيح مسلم، 2581",
            attribution = "من حديث النبي ﷺ عن المفلس يوم القيامة",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=2&mainId=19432",
            sourceLinks = listOf(
                DhikrSourceLink("نص الحديث وشرحه · الدرر السنيّة", "https://dorar.net/h/FebzfrqT"),
            ),
        ))
        add(Remembrance(
            id = "C066", quran = true,
            title = "قل «لا أعلم» حين تجهل",
            deed = "قد يسألك صاحبك عن خبر أو حكم ولا تعرفه. الأمانة أن تصرّح بحدود علمك وتترك الجواب حتى تتثبّت.",
            text = "",
            reference = "سورة الإسراء، الآية 36 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 36", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya36.html"),
            ),
        ))
        add(Remembrance(
            id = "C067", quran = false,
            title = "ارفق بالناس",
            deed = "إذا أخطأ أحد أمامك، فبإمكانك أن تبيّن له الخطأ بصوت هادئ. الكلمة اللطيفة أيسر عليه أن يسمعها ويعمل بها.",
            text = "إن الرفق لا يكون في شيء إلا زانه",
            reference = "صحيح مسلم 2594",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4698",
        ))
        add(Remembrance(
            id = "C068", quran = false,
            title = "أبعِد الكأس حين تتنفّس",
            deed = "إذا احتجت إلى نفس وأنت تشرب، فأبعد الإناء عن فمك ثم عد إلى شرابك. هكذا تحفظ أدب الشرب.",
            text = "فلا يتنفس في الإناء",
            reference = "صحيح البخاري 153",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/149",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/5653"),
            ),
        ))
        add(Remembrance(
            id = "C069", quran = true,
            title = "نادِ الناس بما يحبّون",
            deed = "قد يضحك أصحابك من لقب يجرح واحدًا منهم. نادِه باسمه، حتى لو اعتاد الآخرون ذلك اللقب منذ سنين.",
            text = "",
            reference = "سورة الحجرات، الآية 11 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceNote = "تميّز الآية بين السخرية والطعن في الناس والتنابز بالألقاب. تتناول البطاقة الألقاب التي يكرهها أصحابها.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحجرات 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya11.html"),
            ),
        ))
        add(Remembrance(
            id = "C070", quran = true,
            title = "لا تمنّ على من ساعدته",
            deed = "إذا ساعدت قريبًا ثم اختلفتما، فلا تقل له «أين كنت لولا مساعدتي؟». أعطه لوجه الله واحفظ كرامته بعد العطاء.",
            text = "",
            reference = "سورة البقرة، الآية 261 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 262", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya262.html"),
            ),
        ))
        add(Remembrance(
            id = "C071", quran = true,
            title = "قل الحقّ ولو كان في قريبك",
            deed = "إذا خاصم قريبك أحدًا وأنت تعرف ما جرى، فلا تغيّر ما تقول لتحميه من العتاب. اذكر حقّ كلّ واحد منهما.",
            text = "",
            reference = "سورة الأنعام، الآية 153 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/6/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنعام 152", "https://quran.ksu.edu.sa/tafseer/saadi/sura6-aya152.html"),
            ),
        ))
        add(Remembrance(
            id = "C072", quran = true,
            title = "أصلح عملك بعد التوبة",
            deed = "اجعل للرجوع إلى الله أثرًا يراه من يتعامل معك. إن تبت من أذى اللسان مثلًا، فابدأ بحفظ كرامة من حولك.",
            text = "",
            reference = "سورة الفرقان، الآية 71 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/25/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الفرقان 71", "https://quran.ksu.edu.sa/tafseer/saadi/sura25-aya71.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC073() {
        add(Remembrance(
            id = "C073", quran = false,
            title = "حيِّ المسجد بركعتين",
            deed = "إذا دخلت المسجد وأردت الجلوس، فمن السنّة أن تصلّي ركعتين أولًا. اجعل بداية جلستك فيه عبادة لله.",
            text = "فليركع ركعتين قبل أن يجلس",
            reference = "صحيح البخاري 444",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/65091",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/22946"),
            ),
        ))
        add(Remembrance(
            id = "C074", quran = true,
            title = "أعطِ قريبك حقّه",
            deed = "قد يحتاج قريبك إلى من يوصله إلى موعد أو يجلس معه ساعة. اسأل عنه حتى تعرف صلةً تنفعه فعلًا.",
            text = "",
            reference = "سورة الإسراء، الآية 26 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 26", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya26.html"),
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الأرحام", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C075", quran = true,
            title = "الآخرة خير وأبقى",
            deed = "يسهل أن تبذل جهدك كلّه فيما ترى ثمرته الآن. تذكّر أن ما تعمله لله ستجد ثوابه حين تترك الدنيا وما جمعت فيها.",
            text = "",
            reference = "سورة الأعلى، الآية 17 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/87/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعلى 17", "https://quran.ksu.edu.sa/tafseer/saadi/sura87-aya17.html"),
            ),
        ))
        add(Remembrance(
            id = "C076", quran = true,
            title = "تزيّن للصلاة",
            deed = "حين تقف للصلاة، اختر من ثيابك النظيفة الساترة ما تيسّر. البس ما يليق بالعبادة ولو صلّيت بعيدًا عن أعين الناس.",
            text = "",
            reference = "سورة الأعراف، الآية 29 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 31", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya31.html"),
            ),
        ))
        add(Remembrance(
            id = "C077", quran = true,
            title = "ادعُ الله بما في قلبك",
            deed = "قد تعجز عن وصف همّك حتى لأقرب الناس إليك. ادعُ ربّك بما تستطيع من كلام، فهو قريب يسمعك ويعلم ما بك.",
            text = "",
            reference = "سورة البقرة، الآية 185 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "جاءت هذه الآية بين آيات الصيام، وفيها قرب الله من الداعي ودعوته إلى الإيمان والاستجابة لأمره.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 186", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya186.html"),
            ),
        ))
        add(Remembrance(
            id = "C078", quran = false,
            title = "ما تنفقه لله يبقى لك",
            deed = "المال الذي تتركه يرثه غيرك، وما تنفقه في الخير تجد ثوابه عند الله. تذكّر ذلك حين يتردّد قلبك في العطاء.",
            text = "فإنّ مالَه ما قدّم، ومالَ وارثِه ما أخّر.",
            reference = "صحيح البخاري، 6442",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/10296",
        ))
        add(Remembrance(
            id = "C079", quran = true,
            title = "لا تقل «حرام» بغير علم",
            deed = "قد تنفر من عادة لأنك لم تألفها. قل ما تعرفه عنها، ولا تنسب تحريمها إلى الله حتى تعلم حكمها.",
            text = "",
            reference = "سورة النحل، الآية 116 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 116", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya116.html"),
            ),
        ))
        add(Remembrance(
            id = "C080", quran = false,
            title = "أحبّ لأخيك ما تحبّ لنفسك",
            deed = "حين تسمع بفرصة نافعة تناسب صديقًا، فدلّه عليها كما تحبّ أن يصنع معك. افرح له إذا نال منها خيرًا.",
            text = "لا يؤمن أحدكم حتى يحبّ لأخيه ما يحبّ لنفسه",
            reference = "صحيح البخاري 13",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/12",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/7317"),
            ),
        ))
        add(Remembrance(
            id = "C081", quran = false,
            title = "لا تعِب الطعام",
            deed = "إذا قُدّم لك طبق لا تحبّه، فاتركه من غير كلام يجرح من أعدّه. كان النبي ﷺ يأكل مما يشتهي ويدع ما لا يشتهي.",
            text = "ما عاب النبي ﷺ طعامًا قط",
            reference = "صحيح البخاري 5409",
            attribution = "من وصف أبي هريرة رضي الله عنه للنبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4989",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/16014"),
            ),
        ))
        add(Remembrance(
            id = "C082", quran = true,
            title = "اختر أحسن الكلام عند الخلاف",
            deed = "بدل أن تقول لصاحبك «أنت لا تفهم»، قل له «دعني أوضّح ما أقصد». تستطيع أن تبيّن رأيك وتحفظ الودّ بكلمة واحدة.",
            text = "",
            reference = "سورة الإسراء، الآية 53 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 53", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya53.html"),
                DhikrSourceLink("قواعد قرآنية · وقولوا للناس حسنًا", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C083", quran = true,
            title = "قدّم كلمة طيّبة إن تعذّر العطاء",
            deed = "إذا لم تستطع أن تساعد بالمال، فكلّم صاحب الحاجة برفق. الكلمة الكريمة خير من مال يتبعه تجريح.",
            text = "",
            reference = "سورة البقرة، الآية 262 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 263", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya263.html"),
                DhikrSourceLink("قواعد قرآنية · وقولوا للناس حسنًا", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C084", quran = true,
            title = "لا تبخس الناس قيمة عملهم",
            deed = "إذا ساهم زميلك في عمل أثنى الناس عليه، فاذكر ما أنجزه باسمه. ومن استأجرته لعمل فأعطه ما اتفقتما عليه من غير انتقاص.",
            text = "",
            reference = "سورة الشعراء، الآية 183 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/26/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشعراء 183", "https://quran.ksu.edu.sa/tafseer/saadi/sura26-aya183.html"),
                DhikrSourceLink("قواعد قرآنية · ولا تبخسوا الناس أشياءهم", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C085", quran = true,
            title = "اصدق في توبتك",
            deed = "التوبة النصوح رجوع صادق إلى الله. اترك الذنب، واندم على ما مضى، واعزم في قلبك أن تجتنبه.",
            text = "",
            reference = "سورة التحريم، الآية 8 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/66/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التحريم 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura66-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C086", quran = false,
            title = "أبعِد ما يشغلك عن صلاتك",
            deed = "إذا قُدّم الطعام وأنت شديد الجوع، أو احتجت إلى قضاء حاجتك، فاقضِ حاجتك ثم صلِّ بقلب حاضر ما دام وقت الصلاة يتّسع.",
            text = "لا صلاة بحضرة الطعام ولا هو يدافعه الأخبثان",
            reference = "صحيح مسلم 560",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3088",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/CQxcIwFm?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C087", quran = true,
            title = "اصبر على تعليم أهلك الصلاة",
            deed = "إذا أخطأ ابنك في الصلاة بعد أن علّمته، فأرِه كيف يصلّي مرّة أخرى. دعه يرى منك الصبر عليها كما يسمع منك الأمر بها.",
            text = "",
            reference = "سورة طه، الآية 131 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/20/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · طه 132", "https://quran.ksu.edu.sa/tafseer/saadi/sura20-aya132.html"),
            ),
        ))
        add(Remembrance(
            id = "C088", quran = true,
            title = "اجعل دنياك عونًا لآخرتك",
            deed = "من رزقك الذي تطلب به الآخرة علمٌ تعلّمه لغيرك، ومالٌ تنفقه على أهلك ومحتاجٍ تعرفه. استمتع بما أباحه الله لك وأحسن كما أحسن إليك.",
            text = "",
            reference = "سورة القصص، الآية 77 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/28/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · القصص 77", "https://quran.ksu.edu.sa/tafseer/saadi/sura28-aya77.html"),
            ),
        ))
        add(Remembrance(
            id = "C089", quran = true,
            title = "حافظ على الصلوات الخمس",
            deed = "تتغيّر مواعيد العمل والدراسة، وتبقى الصلاة من ثوابت يوم المسلم. رتّب شؤونك بما يعينك على المحافظة عليها كلها.",
            text = "",
            reference = "سورة البقرة، الآية 236 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 238", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya238.html"),
            ),
        ))
        add(Remembrance(
            id = "C090", quran = true,
            title = "لا تيأس من رحمة الله",
            deed = "مهما كثرت ذنوبك فالعودة إلى الله مفتوحة لك. اترك الذنب واطلب مغفرته وأنت ترجو رحمته.",
            text = "",
            reference = "سورة الزمر، الآية 50 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/39/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الزمر 53", "https://quran.ksu.edu.sa/tafseer/saadi/sura39-aya53.html"),
            ),
        ))
        add(Remembrance(
            id = "C091", quran = true,
            title = "حتى الأيدي والأرجل تشهد",
            deed = "يصف الله يومًا تُختم فيه أفواه أناس وتشهد أيديهم وأرجلهم بما فعلوا. ما تخفيه عن أعين الناس اليوم يعلمه الله.",
            text = "",
            reference = "سورة يس، الآية 64 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/36/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يس 65", "https://quran.ksu.edu.sa/tafseer/saadi/sura36-aya65.html"),
            ),
        ))
        add(Remembrance(
            id = "C092", quran = true,
            title = "اعمل بما تنصح به",
            deed = "إذا كنت تطلب من ابنك أن يصدق، فليسمعك تصدق حين يكون الاعتراف بخطئك صعبًا. أنت أيضًا مخاطَب بالخير الذي تدعو إليه.",
            text = "",
            reference = "سورة البقرة، الآية 43 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 44", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya44.html"),
            ),
        ))
        add(Remembrance(
            id = "C093", quran = false,
            title = "اختر جلساءك بعناية",
            deed = "الصاحب يؤثّر في كلامك وعاداتك ولو لم يقصد أن يعلّمك. اقترب ممن تجد نفسك معه أصدق وأحسن خُلقًا.",
            text = "مثل الجليس الصالح والسوء كحامل المسك ونافخ الكير",
            reference = "صحيح البخاري 5534",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5108",
        ))
        add(Remembrance(
            id = "C094", quran = false,
            title = "أجِب دعوة أخيك",
            deed = "إذا دعاك أخوك إلى طعام فلبِّ دعوته ما استطعت. وإن كان لك عذر، فأخبره بلطف حتى لا يبقى ينتظرك.",
            text = "وإذا دعاك فأجبه",
            reference = "صحيح مسلم 2162",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/1781",
        ))
        add(Remembrance(
            id = "C095", quran = true,
            title = "اخفض صوتك",
            deed = "في البيت أو في نقاش بين الأصحاب، تكلّم بصوت يسمعه من أمامك. رفع الصوت قد يحوّل مسألة صغيرة إلى خصام.",
            text = "",
            reference = "سورة لقمان، الآية 18 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/31/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · لقمان 19", "https://quran.ksu.edu.sa/tafseer/saadi/sura31-aya19.html"),
            ),
        ))
        add(Remembrance(
            id = "C096", quran = true,
            title = "تفقّد من يستحي أن يسأل",
            deed = "قد يسألك محتاج فتنتبه إليه، ويستحي آخر فلا تعرف ما ينقصه. تفقّد من تعرف حاله، وساعده بما يصون خصوصيّته.",
            text = "",
            reference = "سورة البقرة، الآية 272 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 273", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya273.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC097() {
        add(Remembrance(
            id = "C097", quran = true,
            title = "لا تدافع عن خيانة تعرفها",
            deed = "الوفاء لصديقك أن تساعده على ردّ الحقّ إلى أهله. إذا عرفت خيانته، فلا تخترع له حجّة تُحمّل بريئًا خطأه.",
            text = "",
            reference = "سورة النساء، الآية 106 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 107", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya107.html"),
            ),
        ))
        add(Remembrance(
            id = "C098", quran = true,
            title = "بادر بالتوبة",
            deed = "لا تنتظر أن تتغيّر ظروفك حتى تتوب من ذنب تعرفه. ابدأ بتركه، وإن كان لكسبك أو لصحبتك أثر فيه فغيّر ما تستطيع منه.",
            text = "",
            reference = "سورة النساء، الآية 17 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 17", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya17.html"),
            ),
        ))
        add(Remembrance(
            id = "C099", quran = false,
            title = "تعلّم الفاتحة جيدًا",
            deed = "للفاتحة مكانة عظيمة في الصلاة. إن شقّ عليك حرف أو آية، فاقرأها على من يحسنها حتى تتعلّمها على وجهها.",
            text = "لا صلاة لمن لم يقرأ بفاتحة الكتاب",
            reference = "صحيح البخاري 756",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/714",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/I6TjZMh9/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C100", quran = true,
            title = "علّم ابنك أن يعبد الله وحده",
            deed = "نادى لقمان ابنه بمحبة وهو يعلّمه التوحيد. حدّث طفلك بكلمات يفهمها عن الله الذي خلقه ويرزقه، وعلّمه أن يعبده وحده.",
            text = "",
            reference = "سورة لقمان، الآية 12 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/31/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · لقمان 13", "https://quran.ksu.edu.sa/tafseer/saadi/sura31-aya13.html"),
            ),
        ))
        add(Remembrance(
            id = "C101", quran = true,
            title = "قدّم ما يبقى لك عند الله",
            deed = "تفرح بمالك وبأبنائك، وهي نعم تحبّها. وحين تبذل مالًا في الخير أو تعلّم ولدك صلاةً، ترجو من الله ثوابًا يبقى لك.",
            text = "",
            reference = "سورة الكهف، الآية 45 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 46", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya46.html"),
            ),
        ))
        add(Remembrance(
            id = "C102", quran = true,
            title = "اخشع في صلاتك",
            deed = "بين يدي الله تقف في صلاتك. استمع إلى ما تتلوه من آيات، وإن شرد ذهنك فعُد إلى معنى ما تقول.",
            text = "",
            reference = "سورة المؤمنون، الآية 2 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/23/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المؤمنون 2", "https://quran.ksu.edu.sa/tafseer/saadi/sura23-aya2.html"),
            ),
        ))
        add(Remembrance(
            id = "C103", quran = true,
            title = "اسأل الله الثبات",
            deed = "قد تعرف الصواب ثم تميل عنه حين تخاف كلام الناس. اسأل الله أن يثبّت قلبك على الهدى الذي عرفته.",
            text = "",
            reference = "سورة آل عمران، الآية 8 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C104", quran = false,
            title = "لا تدلّ غيرك على معصية",
            deed = "قد تنشر ما يسهّل معصية، ثم تنسى ما نشرت ويعمل به غيرك. تذكّر أن من دعا إلى ضلالة كان عليه مثل إثم من تبعه فيها.",
            text = "ومن دعا إلى ضلالة كان عليه من الإثم مثل آثام من تبعه، لا ينقص ذلك من آثامهم شيئًا.",
            reference = "صحيح مسلم، 2674",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/837",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · لم نفعلها وحُسبت علينا", "https://iosakran.com/maqalat/لم-نفعلها-وحسبت-علينا/"),
            ),
        ))
        add(Remembrance(
            id = "C105", quran = true,
            title = "لا تدّعِ عملًا لم تفعله",
            deed = "قد يُثنى على فريقك بعمل لم تشارك فيه. انسب الجهد لأصحابه واصدق حين تتحدّث عن دورك.",
            text = "",
            reference = "سورة الصف، الآية 2 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/61/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الصف 2", "https://quran.ksu.edu.sa/tafseer/saadi/sura61-aya2.html"),
            ),
        ))
        add(Remembrance(
            id = "C106", quran = false,
            title = "ابدأ من تلقاه بالسلام",
            deed = "إذا دخلت مجلسًا فيه من تعرف ومن لا تعرف، فألقِ السلام على الجميع. بذل السلام من طيب المعاملة.",
            text = "أفشوا السلام بينكم",
            reference = "صحيح مسلم 54",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3361",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/1Uk987iN?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C107", quran = false,
            title = "لا تُقِم أحدًا لتجلس مكانه",
            deed = "إذا سبقك شخص إلى مقعد، فاحفظ له مكانه. اطلب من الجميع أن يفسحوا أو ابحث عن موضع آخر.",
            text = "لا يقيم الرجل الرجل من مجلسه ثم يجلس فيه",
            reference = "صحيح البخاري 6269",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5798",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/2361"),
            ),
        ))
        add(Remembrance(
            id = "C108", quran = true,
            title = "أقبل على من يكلّمك",
            deed = "أعطِ من يخاطبك وجهك واهتمامك. إعراضك عنه تكبّرًا يجرحه، مهما كان عمله أو سنّه.",
            text = "",
            reference = "سورة لقمان، الآية 17 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/31/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · لقمان 18", "https://quran.ksu.edu.sa/tafseer/saadi/sura31-aya18.html"),
            ),
        ))
        add(Remembrance(
            id = "C109", quran = true,
            title = "اجعل للصدقة نصيبًا من مالك",
            deed = "قد تعرف حاجة أسرة في وقت لا يجمع فيه أحد تبرّعات. يسعك أن توصل إليها ما تقدر عليه، ليلًا أو نهارًا.",
            text = "",
            reference = "سورة البقرة، الآية 273 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 274", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya274.html"),
            ),
        ))
        add(Remembrance(
            id = "C110", quran = true,
            title = "لا تُلقِ خطأك على بريء",
            deed = "قد يُلام زميل على خطأ ارتكبتَه أنت. قل «أنا من فعل ذلك» قبل أن يُحاسَب بريء على فعلك.",
            text = "",
            reference = "سورة النساء، الآية 111 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 112", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya112.html"),
            ),
        ))
        add(Remembrance(
            id = "C111", quran = true,
            title = "لا تفقد الأمل في فرج الله",
            deed = "بعد غياب يوسف بسنين، أرسل يعقوب أبناءه يبحثون عنه. إذا طال انتظارك، فارجُ فرج الله وواصل السعي فيما تقدر عليه.",
            text = "",
            reference = "سورة يوسف، الآية 87 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/12/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يوسف 87", "https://quran.ksu.edu.sa/tafseer/saadi/sura12-aya87.html"),
            ),
        ))
        add(Remembrance(
            id = "C112", quran = false,
            title = "صلِّ ما نسيت حين تذكره",
            deed = "من نسي صلاة مفروضة ثم تذكّرها فليصلّها. لا ينتظر موعد الصلاة نفسها من اليوم التالي.",
            text = "من نسي صلاة فليصل إذا ذكرها",
            reference = "صحيح البخاري 597",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/65088",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/DoP999M8/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C113", quran = true,
            title = "علّم طفلك أن الله يعلم عمله",
            deed = "حين يفعل صغيرك خيرًا ولا يراه أحد، ذكّره أن الله يعلمه. حتى العمل الصغير له قدره عند الله.",
            text = "",
            reference = "سورة لقمان، الآية 15 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/31/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · لقمان 16", "https://quran.ksu.edu.sa/tafseer/saadi/sura31-aya16.html"),
            ),
        ))
        add(Remembrance(
            id = "C114", quran = true,
            title = "لا تستصغر خيرًا تفعله",
            deed = "قد تنسى أنت كلمة شجّعت بها خائفًا، أو جرعة ماء قدّمتها لعطشان. الله يعلمها ويجزي على الخير مهما صغر.",
            text = "",
            reference = "سورة الزلزلة، الآية 8 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/99/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الزلزلة 7", "https://quran.ksu.edu.sa/tafseer/saadi/sura99-aya7.html"),
            ),
        ))
        add(Remembrance(
            id = "C115", quran = false,
            title = "دع ما يريبك",
            deed = "إذا أشكل عليك هل يحلّ لك مال عُرض عليك، فتوقّف حتى تسأل. وإن وجدت طريقًا تعرف أنه حلال، فاسلكه مطمئنًا.",
            text = "دع ما يريبك إلى ما لا يريبك.",
            reference = "جامع الترمذي، 2518",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/4564",
        ))
        add(Remembrance(
            id = "C116", quran = true,
            title = "ادعُ الله بأسمائه الحسنى",
            deed = "إذا طلبت الرحمة فقل يا رحيم، وإذا طلبت المغفرة فقل يا غفور. اختر من أسماء الله ما يناسب حاجتك.",
            text = "",
            reference = "سورة الأعراف، الآية 180 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 180", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya180.html"),
            ),
        ))
        add(Remembrance(
            id = "C117", quran = false,
            title = "ستُسأل عن مالك من أين جاء وأين ذهب",
            deed = "إذا عرض عليك ربح فيه غشّ، فتذكّر أنك ستُسأل كيف كسبت مالك. وحين تنفقه، تذكّر أنك ستُسأل أيضًا أين أنفقته.",
            text = "وعن ماله من أين اكتسبه وفيم أنفقه.",
            reference = "جامع الترمذي، 2417",
            attribution = "من حديث النبي ﷺ عمّا يُسأل عنه العبد يوم القيامة",
            sourceUrl = "https://dorar.net/h/0qV61ODK/osoul",
            sourceLinks = listOf(
                DhikrSourceLink("نص الحديث وشرحه · الدرر السنيّة", "https://dorar.net/h/0qV61ODK"),
            ),
        ))
        add(Remembrance(
            id = "C118", quran = true,
            title = "أحسِن السؤال حين تتعلّم",
            deed = "سأل موسى الخَضِر بأدب أن يصحبه ليتعلّم منه. ومن الأدب مع من يعلّمك أن تنصت لجوابه، ثم تسأل عمّا بقي غامضًا.",
            text = "",
            reference = "سورة الكهف، الآية 65 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 66", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya66.html"),
            ),
        ))
        add(Remembrance(
            id = "C119", quran = false,
            title = "بادر بالسلام بعد الخصام",
            deed = "إن اختلفت مع صاحبك في أمر من أمور الدنيا، فلا تجعل المقاطعة تطول. افتح باب الكلام بالسلام ولو كنت تنتظر مبادرته.",
            text = "وخيرهما الذي يبدأ بالسلام",
            reference = "صحيح البخاري 6077",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5613",
        ))
        add(Remembrance(
            id = "C120", quran = false,
            title = "لا تكرّر طرق الباب بإلحاح",
            deed = "إذا استأذنت ثلاث مرّات ولم يؤذن لك فارجع. قد يكون أهل البيت مشغولين أو لا يقدرون على الاستقبال.",
            text = "إذا استأذن أحدكم ثلاثًا فلم يؤذن له فليرجع",
            reference = "صحيح البخاري 6245",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5776",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/425"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC121() {
        add(Remembrance(
            id = "C121", quran = true,
            title = "استأذن قبل أن تدخل",
            deed = "حتى بيت القريب له حرمته. سلّم واطلب الإذن، وانتظر الجواب قبل أن تفتح الباب.",
            text = "",
            reference = "سورة النور، الآية 27 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 27", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya27.html"),
            ),
        ))
        add(Remembrance(
            id = "C122", quran = true,
            title = "أنفق في اليسر والضيق",
            deed = "حين يقلّ دخلك قد تصغر صدقتك أيضًا. أعطِ قدر ما تسمح به حالك، ولا تستهن بالقليل.",
            text = "",
            reference = "سورة آل عمران، الآية 134 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 134", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya134.html"),
            ),
        ))
        add(Remembrance(
            id = "C123", quran = true,
            title = "لا تخلط الحقّ بالباطل",
            deed = "قد تنقل كلمات قالها شخص فعلًا وتحذف الجملة التي بيّن فيها قصده. احكِ ما جرى بأمانة حتى يفهم السامع المعنى كما قيل.",
            text = "",
            reference = "سورة البقرة، الآية 41 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 42", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya42.html"),
            ),
        ))
        add(Remembrance(
            id = "C124", quran = true,
            title = "تذكّر اليسر عند العسر",
            deed = "قد تمرّ بأيام لا ترى آخرها. استأنس بوعد الله باليسر، وخذ ما تقدر عليه من أسباب الفرج.",
            text = "",
            reference = "سورة الشرح، الآية 5 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/94/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشرح 5", "https://quran.ksu.edu.sa/tafseer/saadi/sura94-aya5.html"),
            ),
        ))
        add(Remembrance(
            id = "C125", quran = false,
            title = "حافظ على ركعات السنّة",
            deed = "بشّر النبي ﷺ من صلّى لله اثنتي عشرة ركعة تطوّعًا في يومه وليلته ببيت في الجنّة. تعرّف إلى السنن الرواتب وحافظ عليها.",
            text = "ما من عبد مسلم يصلّي لله كل يوم ثنتي عشرة ركعة تطوّعًا غير فريضة إلا بنى الله له بيتًا في الجنّة",
            reference = "صحيح مسلم 728",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=13542",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/UySKEpkY"),
            ),
        ))
        add(Remembrance(
            id = "C126", quran = true,
            title = "علّم الصغار الاستئذان",
            deed = "علّم طفلك أن يطرق باب غرفة والديه وينتظر الجواب قبل الفجر، وعند راحة الظهيرة حين يخفّفان ثيابهما، وبعد صلاة العشاء.",
            text = "",
            reference = "سورة النور، الآية 56 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 58", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya58.html"),
            ),
        ))
        add(Remembrance(
            id = "C127", quran = true,
            title = "لا تستهِن بأذى صغير",
            deed = "الكلمة التي أحرجت بها أحدًا قد تبدو لك هينة بعد أن ينفضّ المجلس. تذكّر أنك ستجد حتى القليل من عملك، واعتذر إن آذيت.",
            text = "",
            reference = "سورة الزلزلة، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/99/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الزلزلة 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura99-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C128", quran = true,
            title = "اجعل لصلاتك أثرًا في خُلقك",
            deed = "الصلاة تذكّرك بالله وتنهى عن الفحشاء والمنكر. وحين تخرج منها ويعرض لك ما حرّم الله، فاذكر من كنت واقفًا بين يديه.",
            text = "",
            reference = "سورة العنكبوت، الآية 45 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/29/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · العنكبوت 45", "https://quran.ksu.edu.sa/tafseer/saadi/sura29-aya45.html"),
            ),
        ))
        add(Remembrance(
            id = "C129", quran = true,
            title = "استغفر الله إذا أخطأت",
            deed = "إذا وقعت في ذنب فباب الاستغفار قريب. اعترف بخطئك بينك وبين الله واسأله أن يغفر لك.",
            text = "",
            reference = "سورة النساء، الآية 109 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 110", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya110.html"),
            ),
        ))
        add(Remembrance(
            id = "C130", quran = false,
            title = "نيّة الخير تُكتب لك حسنة",
            deed = "قد تعزم على زيارة مريض ثم يمنعك المرض أنت أيضًا. يعلم الله أنك أردت الخير بصدق، ومن فضله أن يكتب لك حسنة على نيّتك.",
            text = "من همَّ بحسنة فلم يعملها كُتبت له حسنة.",
            reference = "صحيح مسلم، 130",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=11937",
            sourceLinks = listOf(
                DhikrSourceLink("نص الحديث وشرحه · الدرر السنيّة", "https://dorar.net/h/rGE0WuU7"),
            ),
        ))
        add(Remembrance(
            id = "C131", quran = true,
            title = "اصبر على التعلّم",
            deed = "قد تستعجل الاعتراض في منتصف الشرح، ثم تجد جواب سؤالك في آخره. أنصت، واسأل عمّا بقي لا تفهمه.",
            text = "",
            reference = "سورة الكهف، الآية 68 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 69", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya69.html"),
            ),
        ))
        add(Remembrance(
            id = "C132", quran = false,
            title = "لا تتجاوز إذا شُتمت",
            deed = "من تعرّض للسبّ له أن يطلب حقّه. احذر أن تتجاوز في ردّك فتظلم من ظلمك أو تُدخل أهله في الخصام.",
            text = "المستبّان ما قالا فعلى البادئ ما لم يعتد المظلوم",
            reference = "صحيح مسلم 2587",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4688",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/48oi3JiI"),
            ),
        ))
        add(Remembrance(
            id = "C133", quran = false,
            title = "احفظ السرّ الذي اؤتمنت عليه",
            deed = "حفظ أنس سرّ النبي ﷺ حتى مع أقرب الناس إليه. إذا ائتمنك أحد على أمر خاصّ فلا تجعله حديثًا تتسامر به.",
            text = "أسرّ إليّ النبي ﷺ سرًّا فما أخبرت به أحدًا بعده",
            reference = "صحيح البخاري 6289",
            attribution = "قال أنس بن مالك رضي الله عنه",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5815",
            sourceNote = "استودع النبي ﷺ أنسًا سرًّا، فلم يخبر به حتى حين سألته أمّه. النصّ المعروض من كلام أنس في رواية البخاري.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/LehNtUDl/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C134", quran = true,
            title = "اقبل اعتذار صاحب البيت",
            deed = "إذا قال لك صاحب البيت «الوقت لا يناسبني»، فارجع بطيب نفس. اترك له أن يعتذر من غير أن يشرح لك ما يجري في بيته.",
            text = "",
            reference = "سورة النور، الآية 28 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 28", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya28.html"),
            ),
        ))
        add(Remembrance(
            id = "C135", quran = true,
            title = "شارك المحتاج طعامك",
            deed = "قد يكفي طعام بيتك شخصًا آخر. اجعل للمسكين أو اليتيم نصيبًا مما تأكلون، حتى إن كنت تحبّ ذلك الطعام.",
            text = "",
            reference = "سورة الإنسان، الآية 8 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/76/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإنسان 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura76-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C136", quran = true,
            title = "اجعل حديثك الخاصّ بابًا للخير",
            deed = "قد تستطيع مع صديق أن تجمعا ثمن دواء لمحتاج، أو أن تمهّدا لصلح بين قريبين. هذه أمور يحسن أن تتكلّما فيها على انفراد.",
            text = "",
            reference = "سورة النساء، الآية 113 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 114", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya114.html"),
            ),
        ))
        add(Remembrance(
            id = "C137", quran = true,
            title = "قد يكون الخير فيما تكره",
            deed = "قد تُغلق في وجهك فرصة سعيت إليها. احزن إن حزنت، وتذكّر أن الله يعلم من عاقبتها ما لا تعلم، سواء ظهر لك وجه الخير أم بقي خافيًا.",
            text = "",
            reference = "سورة البقرة، الآية 214 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "وردت الآية في شأن القتال. والتذكير بقصور علم الإنسان عمّا ينفعه مأخوذ من ختامها العامّ.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 216", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya216.html"),
                DhikrSourceLink("قواعد قرآنية · وعسى أن تكرهوا شيئًا", "https://midad.com/collection/461310"),
            ),
        ))
        add(Remembrance(
            id = "C138", quran = false,
            title = "صلِّ ركعتي الضحى",
            deed = "في الضحى فرصة لركعتين تشكر بهما الله على مفاصل جسدك. يبيّن الحديث أن هاتين الركعتين تجزئان عن صدقتها.",
            text = "ويجزئ من ذلك ركعتان يركعهما من الضحى",
            reference = "صحيح مسلم 720",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/1181",
        ))
        add(Remembrance(
            id = "C139", quran = true,
            title = "علّم أبناءك الاستئذان بعد البلوغ",
            deed = "إذا بلغ ابنك أو ابنتك، فعلّمهما أن يستأذنا قبل الدخول على من في غرفته في سائر الأوقات. فقد كَبِرا وصار لهما من أدب الاستئذان ما للكبار.",
            text = "",
            reference = "سورة النور، الآية 57 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 59", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya59.html"),
            ),
        ))
        add(Remembrance(
            id = "C140", quran = true,
            title = "تذكّر أن كلامك يُكتب",
            deed = "قد تنتهي مكالمة وتنسى ما قلت فيها. تذكّر أن كلامك مكتوب، وانتقِ كلماتك في الهاتف كما تنتقيها وأنت أمام من تُكلّمه.",
            text = "",
            reference = "سورة ق، الآية 18 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/50/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · ق 18", "https://quran.ksu.edu.sa/tafseer/saadi/sura50-aya18.html"),
            ),
        ))
        add(Remembrance(
            id = "C141", quran = true,
            title = "استعن بالصلاة حين يثقل همّك",
            deed = "حين يطول عليك أمر، اجمع بين الصبر والصلاة. قف بين يدي الله واسأله العون على ما تحمل.",
            text = "",
            reference = "سورة البقرة، الآية 152 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 153", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya153.html"),
            ),
        ))
        add(Remembrance(
            id = "C142", quran = true,
            title = "اشكُ حزنك إلى الله",
            deed = "فقد يعقوب ابنه فشكا حزنه إلى ربّه. لك أن تدعو الله وأنت حزين، حتى حين تعجز عن وصف ما بك للناس.",
            text = "",
            reference = "سورة يوسف، الآية 86 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/12/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يوسف 86", "https://quran.ksu.edu.sa/tafseer/saadi/sura12-aya86.html"),
            ),
        ))
        add(Remembrance(
            id = "C143", quran = false,
            title = "اعمل وارجُ رحمة الله",
            deed = "أحسن صلاتك وبرّك بالناس، واسأل الله أن يرحمك. مهما كثرت حسناتك، فدخول الجنّة من فضل الله ورحمته.",
            text = "لن يُنجي أحدًا منكم عملُه. قال رجلٌ: ولا إيّاك يا رسول الله؟ قال: ولا إيّاي، إلّا أن يتغمّدني الله منه برحمة.",
            reference = "صحيح مسلم، 2816",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/10055",
        ))
        add(Remembrance(
            id = "C144", quran = true,
            title = "خُذ بما يهديك إليه القرآن",
            deed = "إذا اختلفت الأقوال من حولك، فتأنَّ حتى تفهمها، وارجع إلى هدي القرآن لتعرف ما يرضي الله في موقفك. فإذا تبيّن لك الصواب، فاعمل به ولو خالف ما اعتدت عليه.",
            text = "",
            reference = "سورة الزمر، الآية 17 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/39/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الزمر 18", "https://quran.ksu.edu.sa/tafseer/saadi/sura39-aya18.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC145() {
        add(Remembrance(
            id = "C145", quran = false,
            title = "ليس كل ما تسمعه يُروى",
            deed = "قد تسمع قصصًا عجيبة في مجلس أو تصلك في مجموعة. تعوّد أن تدع ما لا تعرف صحّته حتى لا تكون حلقة في نشر الكذب.",
            text = "كفى بالمرء كذبًا أن يحدث بكل ما سمع",
            reference = "صحيح مسلم، المقدمة",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/26725",
        ))
        add(Remembrance(
            id = "C146", quran = false,
            title = "قابِل الهدية بإحسان",
            deed = "كان النبي ﷺ يقبل الهدية ويكافئ عليها. تقبّل هدية من يحبّك بلطف، وجازِه بما يناسب قدرتك وما يُدخل عليه السرور.",
            text = "كان رسول الله ﷺ يقبل الهدية ويثيب عليها",
            reference = "صحيح البخاري 2585",
            attribution = "قالت عائشة رضي الله عنها",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2396",
            sourceNote = "تصف عائشة عادة النبي ﷺ في قبول الهدية ومكافأة صاحبها. ومعنى «يثيب عليها» أنه يجازي عليها.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/7DKr3mSB?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C147", quran = true,
            title = "أفسح مكانًا لغيرك",
            deed = "إذا دخل على المجلس من يبحث عن مكان، فتحرّك قليلًا وادعُه أن يجلس. قد يسعكما المقعد إذا أفسحت له.",
            text = "",
            reference = "سورة المجادلة، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/58/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المجادلة 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura58-aya11.html"),
            ),
        ))
        add(Remembrance(
            id = "C148", quran = true,
            title = "أخلِص عملك لله",
            deed = "أحسِن إلى غيرك، وصِلْ رحمك ولو قطعوك، واحتسب الأجر عند الله دون أن تنتظر من الناس جزاءً ولا شكرًا. ومن أعظم أسباب سعادة القلب أن تعمل صالحًا ابتغاء وجه الله، مهما كانت الظروف.",
            text = "",
            reference = "سورة الإنسان، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/76/text",
            sourceNote = "تصف الآية الأبرار حين يطعمون المحتاج ابتغاء وجه الله، دون انتظار مكافأة أو ثناء. وفي صحيح البخاري بيان فضل صلة الرحم حتى إن قطعك أقاربك.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإنسان 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura76-aya9.html"),
                DhikrSourceLink("حديث «ليس الواصل بالمكافئ» · صحيح البخاري 5991", "https://sunnah.com/bukhari:5991"),
            ),
        ))
        add(Remembrance(
            id = "C149", quran = true,
            title = "لا تتّفق سرًّا على أذى أحد",
            deed = "قد تتحوّل مجموعة خاصة إلى مكان لتدبير إحراج زميل أو الإضرار به. ارفض المشاركة ووجّه الحديث إلى ما يصلح.",
            text = "",
            reference = "سورة المجادلة، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/58/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المجادلة 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura58-aya9.html"),
            ),
        ))
        add(Remembrance(
            id = "C150", quran = true,
            title = "تذكّر إلى من ترجع عند الفقد",
            deed = "عندما نفقد من نحبّ، نقول «إنّا لله وإنّا إليه راجعون». في هذه الكلمات عزاء للقلب الحزين، فنحن ومن نحبّ لله، وإليه نرجع.",
            text = "",
            reference = "سورة البقرة، الآية 155 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 156", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya156.html"),
            ),
        ))
        add(Remembrance(
            id = "C151", quran = false,
            title = "اختم صلاة الليل بالوتر",
            deed = "إذا صلّيت من الليل، فمن السنّة أن تجعل الوتر آخر صلاتك. اختر وقتًا تقدر على المحافظة عليه.",
            text = "اجعلوا آخر صلاتكم بالليل وترًا",
            reference = "صحيح البخاري 998",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/943",
        ))
        add(Remembrance(
            id = "C152", quran = true,
            title = "عاشر زوجتك بالمعروف",
            deed = "من حُسن عشرتك أن تحسن الكلام مع زوجتك حين تختلفان كما تحسنه حين تتّفقان. أنصت لما يهمّها وتكلّم معها بما تحبّ أن تسمعه منها.",
            text = "",
            reference = "سورة النساء، الآية 19 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 19", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya19.html"),
                DhikrSourceLink("قواعد قرآنية · وعاشروهنّ بالمعروف", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C153", quran = true,
            title = "اترك أثرًا طيّبًا بعدك",
            deed = "قد تعلّم طفلًا سورةً فيكبر فيعلّمها لغيره. فكّر في الخير الذي يستطيع الناس أن يواصلوه بعدك.",
            text = "",
            reference = "سورة يس، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/36/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يس 12", "https://quran.ksu.edu.sa/tafseer/saadi/sura36-aya12.html"),
            ),
        ))
        add(Remembrance(
            id = "C154", quran = true,
            title = "تذكّر الله في صلاتك",
            deed = "حين تقرأ وتسبّح في صلاتك، تذكّر أنك تخاطب ربّك. أعطِ الكلمات وقتها حتى تعي ما تقوله.",
            text = "",
            reference = "سورة طه، الآية 13 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/20/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · طه 14", "https://quran.ksu.edu.sa/tafseer/saadi/sura20-aya14.html"),
            ),
        ))
        add(Remembrance(
            id = "C155", quran = true,
            title = "ادعُ الله عند المرض",
            deed = "حين مسّ الضرّ أيوب، دعا ربّه وذكر رحمته. في أيام المرض اسأل الله العافية وخذ بأسباب العلاج.",
            text = "",
            reference = "سورة الأنبياء، الآية 82 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/21/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنبياء 83", "https://quran.ksu.edu.sa/tafseer/saadi/sura21-aya83.html"),
            ),
        ))
        add(Remembrance(
            id = "C156", quran = true,
            title = "معك ملائكة تكتب أعمالك",
            deed = "قد تساعد إنسانًا ثم يمضي كلٌّ منكما في طريقه ولا يعرف اسم الآخر. ذلك المعروف مكتوب. فقد وكّل الله بك ملائكة يكتبون ما تعمل.",
            text = "",
            reference = "سورة الانفطار، الآيات 10–12 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/82/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الانفطار 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura82-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C157", quran = true,
            title = "اطلب الحكمة من الله",
            deed = "من الحكمة أن تعرف متى تتكلّم ومتى تنتظر. قد تكون نصيحتك صحيحة، ويكون قولها لصاحبها على انفراد أقرب إلى قبوله.",
            text = "",
            reference = "سورة البقرة، الآية 268 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 269", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya269.html"),
            ),
        ))
        add(Remembrance(
            id = "C158", quran = false,
            title = "دُلّ الناس على الخير",
            deed = "قد تعجز عن قضاء حاجة لكنك تعرف من يستطيع. عرّف صاحبها بالطريق أو الشخص المناسب، ولك أجر الدلالة على الخير.",
            text = "من دل على خير فله مثل أجر فاعله",
            reference = "صحيح مسلم 1893",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/3509",
        ))
        add(Remembrance(
            id = "C159", quran = false,
            title = "ابدأ بأقرب جيرانك بابًا",
            deed = "إن كانت عندك هديّة واحدة واحترت أيّ جيرانك تهديها، فابدأ بأقربهم بابًا. بهذا أجاب النبي ﷺ عائشة حين سألته عن جارَيْها.",
            text = "قلتُ: يا رسول الله، إنّ لي جارَيْن، فإلى أيّهما أُهدي؟ قال: إلى أقربهما منكِ بابًا.",
            reference = "صحيح البخاري، 6020",
            attribution = "سألت عائشة رضي الله عنها النبي ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/9385",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · الإهداء للجار", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C160", quran = true,
            title = "رُدّ التحيّة بأحسن منها",
            deed = "إذا قال لك أحد «السلام عليكم»، فردّ عليه السلام. ولك أن تزيد «ورحمة الله»، فتردّ تحيّته بأحسن منها.",
            text = "",
            reference = "سورة النساء، الآية 85 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 86", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya86.html"),
            ),
        ))
        add(Remembrance(
            id = "C161", quran = true,
            title = "أطعم الناس في وقت الجوع",
            deed = "عندما يندر الطعام أو يغلو ثمنه، تشتدّ حاجة الأسر إليه. أعِن بما يصل إلى مائدتهم ويسدّ جوعهم.",
            text = "",
            reference = "سورة البلد، الآية 14 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/90/text",
            sourceNote = "تصف الآيات إطعام الناس في يوم مجاعة، ثم تخصّ بالذكر يتيمًا قريبًا ومسكينًا شديد الفقر.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البلد 14", "https://quran.ksu.edu.sa/tafseer/saadi/sura90-aya14.html"),
            ),
        ))
        add(Remembrance(
            id = "C162", quran = true,
            title = "لا تنشر ما يفضح الناس",
            deed = "إذا وصلتك صورة تنتهك حرمة إنسان، فلا ترسلها ولو إلى صديق واحد. وإن كان صاحبها يحتاج إلى حماية، فاطلب له المساعدة من غير تشهير.",
            text = "",
            reference = "سورة النور، الآية 19 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 19", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya19.html"),
            ),
        ))
        add(Remembrance(
            id = "C163", quran = false,
            title = "دمع العين لا ينافي الصبر",
            deed = "بكى النبي ﷺ حين مات ابنه إبراهيم. إذا فقدت من تحبّ، فلك أن تبكي وتحزن وتسأل الله أن يعينك على قول ما يرضيه.",
            text = "إن العين تدمع والقلب يحزن",
            reference = "صحيح البخاري 1303",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/1220",
        ))
        add(Remembrance(
            id = "C164", quran = false,
            title = "أنصت لخطبة الجمعة",
            deed = "حين يخطب الإمام، اجعل سمعك للخطبة. حتى تنبيه صاحبك بالكلام إلى أن يسكت يفوّت عليك أدب الإنصات.",
            text = "إذا قلت لصاحبك يوم الجمعة أنصت والإمام يخطب فقد لغوت",
            reference = "صحيح البخاري 934",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3107",
            sourceNote = "ضرب الحديث مثالًا بكلمة تقصد بها الخير، وهي تنبيه صاحبك، لبيان شدّة العناية بإنصات المستمع.",
        ))
        add(Remembrance(
            id = "C165", quran = true,
            title = "ارحم شريك حياتك",
            deed = "قد يمرض أحد الزوجين أو يمرّ بيوم ثقيل. في كوب ماء أو كلمة تطمئن أو عمل تحمله عنه معنى من رحمة الزواج.",
            text = "",
            reference = "سورة الروم، الآية 20 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/30/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الروم 21", "https://quran.ksu.edu.sa/tafseer/saadi/sura30-aya21.html"),
            ),
        ))
        add(Remembrance(
            id = "C166", quran = false,
            title = "اجعل لك صدقة جارية",
            deed = "إن استطعت، فساهم في شيء يدوم نفعه كماء يشرب منه الناس. من فضل الله أن يستمرّ أجر الصدقة بعد موت صاحبها.",
            text = "إذا مات الإنسان انقطع عنه عمله إلا من ثلاثة، إلا من صدقة جارية أو علم يُنتفع به أو ولد صالح يدعو له",
            reference = "صحيح مسلم 1631",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/3084",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/j8bVoD7A?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C167", quran = true,
            title = "قدّم الجمعة على البيع",
            deed = "إذا نودي للجمعة وأنت ممن تجب عليه، فدع البيع وتوجّه إليها. رتّب مواعيدك حتى لا يزاحمها عملك.",
            text = "",
            reference = "سورة الجمعة، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/62/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الجمعة 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura62-aya9.html"),
            ),
        ))
        add(Remembrance(
            id = "C168", quran = true,
            title = "اسأل الله من خيره",
            deed = "بعد أن سقى موسى للمرأتين، جلس في الظل وسأل ربّه الخير. اعمل بما تستطيع واسأل الله ما تحتاجه.",
            text = "",
            reference = "سورة القصص، الآية 24 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/28/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · القصص 24", "https://quran.ksu.edu.sa/tafseer/saadi/sura28-aya24.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC169() {
        add(Remembrance(
            id = "C169", quran = false,
            title = "ارجُ مغفرة الله لما ستره عليك",
            deed = "إذا تذكّرت ذنبًا ستره الله عليك، فاستغفره وارجُ عفوه. أخبر النبي ﷺ عن مؤمن يذكّره الله بذنوبه يوم القيامة ثم يغفرها له.",
            text = "سترتُها عليك في الدنيا، وأنا أغفرها لك اليوم.",
            reference = "صحيح البخاري، 2441",
            attribution = "من حديث النبي ﷺ عمّا يقوله الله للمؤمن يوم القيامة",
            sourceUrl = "https://dorar.net/h/k7sjDwxw/osoul",
        ))
        add(Remembrance(
            id = "C170", quran = true,
            title = "علّم أهلك ما تعلّمت",
            deed = "إذا فهمت مسألة يحتاج إليها أهل بيتك، فاشرحها لهم بكلمات يسهل فهمها. قد ينتفعون بسؤال تعلّمت أنت جوابه.",
            text = "",
            reference = "سورة التوبة، الآية 123 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التوبة 122", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya122.html"),
            ),
        ))
        add(Remembrance(
            id = "C171", quran = false,
            title = "أعِن الأرملة في حاجتها",
            deed = "قد تحتاج أرملة إلى من يشتري دواءها أو يرافقها لإنهاء إجراءاتها. اسألها عمّا ينفعها، واحترم اختيارها.",
            text = "الساعي على الأرملة والمسكين كالمجاهد في سبيل الله",
            reference = "صحيح البخاري 5353",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4934",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/151176"),
            ),
        ))
        add(Remembrance(
            id = "C172", quran = false,
            title = "أطعم الحيوان الذي في رعايتك",
            deed = "الحيوان الذي تحبسه في بيتك يعتمد عليك في طعامه وشرابه. وإذا سافرت، فتأكّد أنّ هناك من يرعاه في غيابك.",
            text = "عُذِّبت امرأة في هِرّة سجنتها حتى ماتت، فدخلت فيها النار.",
            reference = "صحيح مسلم، 2242",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/3265",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الحيوان", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C173", quran = true,
            title = "سلّم عند دخول البيت",
            deed = "ابدأ زيارتك أو عودتك إلى أهلك بالسلام. في هذه التحيّة دعاء بالسلامة والبركة لمن تلقاه.",
            text = "",
            reference = "سورة النور، الآية 59 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 61", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya61.html"),
            ),
        ))
        add(Remembrance(
            id = "C174", quran = true,
            title = "شجّع على إطعام المسكين",
            deed = "قد تعجز عن إطعام أسرة وحدك وتعرف من يستطيع مشاركتك. شجّعه على العطاء واحفظ خصوصيّة من تريدان مساعدته.",
            text = "",
            reference = "سورة الماعون، الآية 3 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/107/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الماعون 3", "https://quran.ksu.edu.sa/tafseer/saadi/sura107-aya3.html"),
            ),
        ))
        add(Remembrance(
            id = "C175", quran = true,
            title = "لا تشهد بالزور",
            deed = "إذا طُلب منك أن تشهد، فقل ما تعلمه بصدق. لا تجزم بما لم تره أو تسمعه مجاملةً لقريب أو خوفًا من عتابه.",
            text = "",
            reference = "سورة الحج، الآية 28 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/22/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحج 30", "https://quran.ksu.edu.sa/tafseer/saadi/sura22-aya30.html"),
            ),
        ))
        add(Remembrance(
            id = "C176", quran = false,
            title = "اصبر عند الصدمة الأولى",
            deed = "ساعة الخبر المؤلم يصعب ضبط اللسان. اسأل الله أن يعينك على الصبر في تلك اللحظة، ولو غلبتك الدموع.",
            text = "إنما الصبر عند الصدمة الأولى",
            reference = "صحيح البخاري 1283",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3295",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/mdCW6cCC/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C177", quran = false,
            title = "علّم غيرك ما أتقنت من القرآن",
            deed = "قد تقدر على تعليم طفلك الفاتحة أو مساعدة صاحبك في سورة تحفظها جيدًا. في تعلّم القرآن وتعليمه فضل عظيم.",
            text = "خيركم من تعلم القرآن وعلمه",
            reference = "صحيح البخاري 5027",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4639",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/ymYWjzdb?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C178", quran = true,
            title = "تشاورا في رعاية طفلكما",
            deed = "جعل القرآن فطام الطفل عن تراضٍ وتشاور بين والديه. اسمع ما يقلق الطرف الآخر، واختارا معًا ما ينفع طفلكما.",
            text = "",
            reference = "سورة البقرة، الآية 231 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 233", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya233.html"),
            ),
        ))
        add(Remembrance(
            id = "C179", quran = false,
            title = "عملك يبقى معك في قبرك",
            deed = "يعود أهل الإنسان بعد دفنه ويبقى معه عمله. حين تبذل جهدك لما يريحك في حياتك، تذكّر أيضًا ما تحبّ أن يصحبك في قبرك.",
            text = "فيرجع أهله وماله ويبقى عمله",
            reference = "صحيح البخاري 6514",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/6033",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/10329"),
                DhikrSourceLink("رقائق القرآن · للاستزادة في استحضار الآخرة", "https://ketabonline.com/ar/books/45059"),
            ),
        ))
        add(Remembrance(
            id = "C180", quran = true,
            title = "تمهّل في تلاوة القرآن",
            deed = "اقرأ القرآن على مهل حتى تبيّن حروفه وتفهم ما تقرأ. وإذا مررت بآية تحرّك قلبك، فأعطها وقتها.",
            text = "",
            reference = "سورة المزمل، الآية 3 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/73/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المزمل 4", "https://quran.ksu.edu.sa/tafseer/saadi/sura73-aya4.html"),
            ),
        ))
        add(Remembrance(
            id = "C181", quran = true,
            title = "اسأل خير الدنيا والآخرة",
            deed = "يسع دعاءك ما تحتاجه في الدنيا وما ترجوه بعد الموت. اسأل الله الخير في الدارين والنجاة من النار كما علّمنا في القرآن.",
            text = "",
            reference = "سورة البقرة، الآية 199 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "يجمع هذا الدعاء حاجات الحياة وما يرجوه المؤمن بعد الموت. لذلك تتسع «حسنة» لخير كثير في الدارين.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 201", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya201.html"),
            ),
        ))
        add(Remembrance(
            id = "C182", quran = true,
            title = "اتّقِ الله حين تكون وحدك",
            deed = "حين تكون وحدك وتقدر على الحرام، اتركه خشيةً لله. وعد الله من يخشونه بالغيب بالمغفرة والأجر الكبير.",
            text = "",
            reference = "سورة الملك، الآية 13 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/67/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الملك 12", "https://quran.ksu.edu.sa/tafseer/saadi/sura67-aya12.html"),
            ),
        ))
        add(Remembrance(
            id = "C183", quran = true,
            title = "تأمّل في خلق السماوات والأرض",
            deed = "تغيّر الليل والنهار واتّساع السماء من آيات الله. امنح نفسك وقتًا تتفكّر فيه في قدرة خالقها.",
            text = "",
            reference = "سورة آل عمران، الآية 190 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 190", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya190.html"),
            ),
        ))
        add(Remembrance(
            id = "C184", quran = false,
            title = "فرّج كربة عن مؤمن",
            deed = "قد يثقل الدَّين على قريبك أو يعجز مريض عن الوصول إلى علاجه. أعِنه بما يخفّف شدّته، وارجُ أن يفرّج الله عنك كربة يوم القيامة.",
            text = "من نفّس عن مؤمن كربة من كرب الدنيا نفّس الله عنه كربة من كرب يوم القيامة",
            reference = "صحيح مسلم 2699",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4867",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/125178"),
            ),
        ))
        add(Remembrance(
            id = "C185", quran = false,
            title = "أعِن من أثقله متاعه",
            deed = "عدّ النبي ﷺ من الصدقة أن تساعد إنسانًا في الركوب أو ترفع له متاعه. اعرض العون على من يصعب عليه حمل حاجاته.",
            text = "أو يرفع عليها متاعه صدقة",
            reference = "صحيح البخاري 2989",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=4841",
        ))
        add(Remembrance(
            id = "C186", quran = true,
            title = "لا تتفاخر بأصلك",
            deed = "بلدك ولونك واسم عائلتك لا تجعل أحدًا دونك. عامل الناس باحترام، وتذكّر أن أكرمهم عند الله أتقاهم.",
            text = "",
            reference = "سورة الحجرات، الآية 13 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحجرات 13", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya13.html"),
                DhikrSourceLink("قواعد قرآنية · إنّ أكرمكم عند الله أتقاكم", "https://midad.com/collection/461310"),
            ),
        ))
        add(Remembrance(
            id = "C187", quran = true,
            title = "أعِر ما ينفع غيرك",
            deed = "قد يحتاج جارك إلى أداة عندك لساعة واحدة. إذا استطعت إعارتها، فلا تحبس نفعًا يسهل عليك بذله.",
            text = "",
            reference = "سورة الماعون، الآية 6 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/107/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الماعون 7", "https://quran.ksu.edu.sa/tafseer/saadi/sura107-aya7.html"),
            ),
        ))
        add(Remembrance(
            id = "C188", quran = true,
            title = "احفظ يمينك",
            deed = "لا تجعل الحلف عادة في كل حديث. وإن حنثت في يمين منعقدة، فتعلّم كفّارتها وأدّها كما بيّن الله.",
            text = "",
            reference = "سورة المائدة، الآية 91 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 89", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya89.html"),
            ),
        ))
        add(Remembrance(
            id = "C189", quran = false,
            title = "ارجُ الأجر حين تتألم",
            deed = "قد يطول عليك وجع لا يدري به الناس. أخبر النبي ﷺ أن الله يكفّر من خطايا المسلم بما يصيبه، حتى الشوكة التي يشاكها.",
            text = "إلا كفر الله بها من خطاياه",
            reference = "صحيح البخاري 5641",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3701",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/9WLN0py9?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C190", quran = false,
            title = "راجع ما حفظت من القرآن",
            deed = "قد يسهل عليك حفظ سورة ثم تتفلّت إذا تركت مراجعتها. ارجع إلى محفوظك في أوقات متقاربة حتى يثبت.",
            text = "تعاهدوا القرآن",
            reference = "صحيح البخاري 5033",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4645",
        ))
        add(Remembrance(
            id = "C191", quran = true,
            title = "لا تنسَ الفضل عند الفراق",
            deed = "إذا انتهى زواج، فتذكّر ما كان بينكما من معروف. أدِّ الحقوق، وإذا سُئلت عمّن فارقت فاذكر إحسانه بإنصاف.",
            text = "",
            reference = "سورة البقرة، الآية 235 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 237", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya237.html"),
                DhikrSourceLink("قواعد قرآنية · ولا تنسوا الفضل بينكم", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C192", quran = false,
            title = "عِش في الدنيا كعابر سبيل",
            deed = "المسافر يأخذ من الطريق ما يعينه، ويعرف أن له وجهةً يرجع إليها. عِش في دنياك وأنت تذكر الدار التي ستقيم فيها.",
            text = "كن في الدنيا كأنك غريب أو عابر سبيل",
            reference = "صحيح البخاري 6416",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5937",
        ))
    }

    private fun MutableList<Remembrance>.addC193() {
        add(Remembrance(
            id = "C193", quran = true,
            title = "تدبّر آية مما تقرأ",
            deed = "قد تمرّ بك آية فيها أمر أو وعد أو دعاء. قف عند معناها، واقرأ تفسيرًا موثوقًا إن أشكل عليك شيء.",
            text = "",
            reference = "سورة ص، الآية 28 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/38/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · ص 29", "https://quran.ksu.edu.sa/tafseer/saadi/sura38-aya29.html"),
            ),
        ))
        add(Remembrance(
            id = "C194", quran = true,
            title = "ادعُ لأبنائك بالمحافظة على الصلاة",
            deed = "من دعاء إبراهيم أن يقيم الصلاة هو وذريته. اسأل الله أن يحبّب الصلاة إليك وإلى أبنائك.",
            text = "",
            reference = "سورة إبراهيم، الآية 42 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/14/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · إبراهيم 40", "https://quran.ksu.edu.sa/tafseer/saadi/sura14-aya40.html"),
            ),
        ))
        add(Remembrance(
            id = "C195", quran = false,
            title = "صلاتك أوّل ما تُحاسَب عليه من عملك",
            deed = "أعطِ صلاتك وقتها، واطمئنّ في ركوعك وسجودك. فهي أوّل ما يُسأل عنه العبد من عمله يوم القيامة.",
            text = "إنّ أوّل ما يُحاسَب به العبد يوم القيامة من عمله صلاتُه.",
            reference = "جامع الترمذي، 413",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/36455",
        ))
        add(Remembrance(
            id = "C196", quran = true,
            title = "احترم اختلاف اللغات والألوان",
            deed = "جعل الله اختلاف ألسنتنا وألواننا آية من آياته. لا تجعل لهجة شخص أو لون بشرته مادّة للتقليل من شأنه.",
            text = "",
            reference = "سورة الروم، الآية 21 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/30/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الروم 22", "https://quran.ksu.edu.sa/tafseer/saadi/sura30-aya22.html"),
            ),
        ))
        add(Remembrance(
            id = "C197", quran = false,
            title = "أعطِ أمّك من وقتك",
            deed = "قد تقضي لأمّك حاجتها في دقائق، وهي تشتاق إلى جلستك وحديثك. اجلس معها واسمعها وهي تحدّثك عمّا يهمّها.",
            text = "من أحق الناس بحسن صحابتي؟ قال: أمك",
            reference = "صحيح البخاري 5971",
            attribution = "من حديث أبي هريرة رضي الله عنه",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5514",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/EV8mxnMk?osoul=1"),
                DhikrSourceLink("موسوعة الأخلاق · آداب برّ الوالدين", "https://books.islam-db.com/book/%D9%85%D9%88%D8%B3%D9%88%D8%B9%D9%87_%D8%A7%D9%84%D8%A7%D8%AE%D9%84%D8%A7%D9%82_%D8%A7%D9%84%D8%AE%D8%B1%D8%A7%D8%B2/343"),
            ),
        ))
        add(Remembrance(
            id = "C198", quran = false,
            title = "طمئن المريض بكلمة طيّبة",
            deed = "حين تزور مريضًا، اختر كلامًا يطمئنه وادعُ له بالعافية. كان النبي ﷺ يقول لمن يعوده «لا بأس، طَهور إن شاء الله».",
            text = "لا بأس طهور إن شاء الله",
            reference = "صحيح البخاري 5662",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5230",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/Us0NnrwN"),
            ),
        ))
        add(Remembrance(
            id = "C199", quran = true,
            title = "أعرض عن الكلام الجارح",
            deed = "إذا انقلب النقاش إلى شتائم، فأنه الحديث بأدب. تستطيع أن تغادر المجلس من غير أن تردّ الإساءة بمثلها.",
            text = "",
            reference = "سورة القصص، الآية 55 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/28/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · القصص 55", "https://quran.ksu.edu.sa/tafseer/saadi/sura28-aya55.html"),
            ),
        ))
        add(Remembrance(
            id = "C200", quran = true,
            title = "آثِر غيرك حين تقدر",
            deed = "قد تقسم طعامك مع شخص فتختار له القطعة التي كنت تشتهيها. من الإيثار أن تقدّم غيرك في شيء لك وتحتاج إليه.",
            text = "",
            reference = "سورة الحشر، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/59/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحشر 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura59-aya9.html"),
            ),
        ))
        add(Remembrance(
            id = "C201", quran = true,
            title = "لا تجعل اليمين عائقًا عن الخير",
            deed = "قد يحلف شخص في غضبه ألّا يصلح بين قريبين. لا يتّخذ يمينه عذرًا لترك البرّ، وليتعلّم ما يلزمه من كفّارة.",
            text = "",
            reference = "سورة البقرة، الآية 222 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 224", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya224.html"),
            ),
        ))
        add(Remembrance(
            id = "C202", quran = false,
            title = "يُكتب لك ما اعتدت من الخير إذا مرضت",
            deed = "قد يمنعك المرض أو السفر من طاعة اعتدتها. من فضل الله أنه يكتب لك مثل ما كنت تعمله وأنت صحيح مقيم.",
            text = "إذا مرض العبد أو سافر كتب له مثل ما كان يعمل مقيمًا صحيحًا",
            reference = "صحيح البخاري 2996",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3553",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/NYgrSDvm/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C203", quran = false,
            title = "واصل القراءة ولو شقّت عليك",
            deed = "إذا شقّت عليك القراءة، فتمهّل وأعد الكلمة التي تعثّرت فيها. للمسلم الذي يقرأ القرآن ويشقّ عليه أجران.",
            text = "والذي يقرأ القرآن ويتتعتع فيه وهو عليه شاق له أجران",
            reference = "صحيح مسلم 798",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/1329",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/16398"),
            ),
        ))
        add(Remembrance(
            id = "C204", quran = true,
            title = "لا تجعل الرجعة وسيلة للأذى",
            deed = "الرجوع إلى الزوجة في العدّة يكون رغبةً في العشرة بالمعروف. لا تستعمله لتطيل عليها الانتظار أو تضيّق عليها.",
            text = "",
            reference = "سورة البقرة، الآية 229 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 231", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya231.html"),
            ),
        ))
        add(Remembrance(
            id = "C205", quran = false,
            title = "اغتنم صحّتك ووقت فراغك",
            deed = "قد يتيسّر لك اليوم أن تزور قريبًا أو تتعلّم ما تحتاجه، ثم يضيق وقتك أو تمرض. اغتنم ما وهبك الله من صحّة وفراغ.",
            text = "نعمتان مغبون فيهما كثير من الناس الصحة والفراغ",
            reference = "صحيح البخاري 6412",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5933",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/Pj2o0Vff?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C206", quran = false,
            title = "لا تستحِ من سؤال تحتاجه في دينك",
            deed = "قد تستحي من سؤال عن الطهارة وتحتاج إلى جوابه لتصلّي. اسأل على انفراد من تثق بعلمه، كما سألت نساء الصحابة عمّا احتجن إليه.",
            text = "نِعم النساء نساء الأنصار، لم يكن يمنعهنّ الحياء أن يتفقّهن في الدين.",
            reference = "صحيح مسلم، 332 · من قول عائشة رضي الله عنها",
            attribution = "قالت عائشة رضي الله عنها",
            sourceUrl = "https://dorar.net/h/ugNvZYOX/osoul",
        ))
        add(Remembrance(
            id = "C207", quran = true,
            title = "اسأل الله صلاح أسرتك",
            deed = "من دعاء عباد الرحمن أن يسرّهم الله بصلاح أزواجهم وذريتهم. ادعُ لأهلك بالخير الذي تحب أن تراه فيهم.",
            text = "",
            reference = "سورة الفرقان، الآية 74 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/25/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الفرقان 74", "https://quran.ksu.edu.sa/tafseer/saadi/sura25-aya74.html"),
            ),
        ))
        add(Remembrance(
            id = "C208", quran = false,
            title = "تذكّر الموت",
            deed = "قد تطول قائمة ما تنوي فعله يومًا، ومنها صلح مع قريب أو توبة من ذنب. تذكّر أن عمرك له نهاية، وبادر إلى الخير الذي تقدر عليه.",
            text = "أكثروا ذِكر هاذم اللذّات.",
            reference = "جامع الترمذي، 2307",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/35799",
            sourceNote = "هاذم اللذّات هو الموت.",
        ))
        add(Remembrance(
            id = "C209", quran = true,
            title = "تأمّل نعمة الماء",
            deed = "كوب الماء الذي تجده حين تعطش نعمة. تذكّر وأنت تشرب مَن أنزل الماء ويسّر لك أن تشربه عذبًا.",
            text = "",
            reference = "سورة الواقعة، الآية 71 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/56/text",
            sourceNote = "يدعو هذا السؤال إلى النظر في الماء المشروب، وتذكّر الآية التالية بمن أنزله من السحاب.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الواقعة 68", "https://quran.ksu.edu.sa/tafseer/saadi/sura56-aya68.html"),
            ),
        ))
        add(Remembrance(
            id = "C210", quran = false,
            title = "صِلْ أصدقاء أبيك",
            deed = "من الوفاء لأبيك أن تكرم من كان يحبّهم. اسأل عن صديقه القديم، وزره أو أعنه إذا احتاج.",
            text = "أبرّ البرّ أن يصل الرجل ودّ أبيه",
            reference = "صحيح مسلم 2552",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4630",
            sourceNote = "يشرح النووي أن صلة أصدقاء الأب وإكرامهم من برّه، لأن الإحسان إليهم كان بسبب مودّته لهم.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الأرحام", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C211", quran = false,
            title = "شيّع جنازة أخيك",
            deed = "من حقوق المسلم اتباع جنازته. إذا تيسّر لك، فصلِّ عليه ورافقه إلى دفنه وادعُ له بالرحمة.",
            text = "واتباع الجنائز",
            reference = "صحيح البخاري 1240",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/1164",
        ))
        add(Remembrance(
            id = "C212", quran = true,
            title = "أحسِن إلى من أساء إليك",
            deed = "إذا أساء إليك زميلٌ في نقاش، ثم رأيته بحاجة إلى مساعدة، فاعرض عليه عونك. قد يكون إحسانك إليه بداية الصلح بينكما.",
            text = "",
            reference = "سورة فصلت، الآية 33 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/41/text",
            sourceNote = "جاءت الآية بعد الثناء على الدعوة إلى الله، وفيها أدبٌ في معاملة من يسيء إليك. ومن صوره عند الطبري والسعدي الحِلْم والعفو والمبادرة بالسلام. وقد يخفّ الجفاء بالإحسان حتى يصير البعيد كالصديق القريب. وتبيّن الآية التالية أن هذا الخُلُق يحتاج إلى صبر.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الطبري", "https://quran.ksu.edu.sa/tafseer/tabary/sura41-aya34.html"),
                DhikrSourceLink("تفسير السعدي", "https://quran.ksu.edu.sa/tafseer/saadi/sura41-aya34.html"),
                DhikrSourceLink("فضل البدء بالسلام · البخاري 6077", "https://sunnah.com/bukhari:6077"),
            ),
        ))
        add(Remembrance(
            id = "C213", quran = true,
            title = "اعتدل في مصروفك",
            deed = "أنفق على حاجاتك وحاجات أهلك بقدر معقول. اجعل في ميزانيتك متّسعًا للواجبات، واحذر الإسراف والتضييق.",
            text = "",
            reference = "سورة الفرقان، الآية 67 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/25/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الفرقان 67", "https://quran.ksu.edu.sa/tafseer/saadi/sura25-aya67.html"),
            ),
        ))
        add(Remembrance(
            id = "C214", quran = true,
            title = "احفظ عهدك",
            deed = "إذا اعتمد أحد على عهد أعطيته، فابقَ وفيًّا له ولو صار الوفاء به أصعب مما توقّعت.",
            text = "",
            reference = "سورة النحل، الآية 91 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceNote = "موضوع الآية الوفاء بالعهد المؤكّد. ليست كلّ عبارة عن خطّة مستقبلية عهدًا بهذه الصفة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 91", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya91.html"),
            ),
        ))
        add(Remembrance(
            id = "C215", quran = true,
            title = "لا تتكبّر بما نلت",
            deed = "إذا اتّسع رزقك فافرح بفضل الله. واحذر أن يدفعك ما أُعطيت إلى التفاخر على من ضاق به رزقه.",
            text = "",
            reference = "سورة الحديد، الآية 22 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/57/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحديد 23", "https://quran.ksu.edu.sa/tafseer/saadi/sura57-aya23.html"),
            ),
        ))
        add(Remembrance(
            id = "C216", quran = false,
            title = "استمع إلى القرآن من غيرك",
            deed = "كان النبي ﷺ يحبّ أن يسمع القرآن من غيره، وطلب من ابن مسعود أن يقرأ عليه. أصغِ إلى تلاوة غيرك وتأمّل ما يخاطبك الله به.",
            text = "إني أحب أن أسمعه من غيري",
            reference = "صحيح البخاري 5050",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4662",
        ))
    }

    private fun MutableList<Remembrance>.addC217() {
        add(Remembrance(
            id = "C217", quran = true,
            title = "أنفق على أهلك بحسب قدرتك",
            deed = "من وسّع الله عليه فليوسّع على من يعول. ومن ضاق رزقه فليعطِ مما عنده بقدر استطاعته.",
            text = "",
            reference = "سورة الطلاق، الآية 7 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/65/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الطلاق 7", "https://quran.ksu.edu.sa/tafseer/saadi/sura65-aya7.html"),
            ),
        ))
        add(Remembrance(
            id = "C218", quran = true,
            title = "تصدّق قبل أن يفوتك العطاء",
            deed = "يذكر القرآن إنسانًا يتمنّى عند الموت أن يُمهَل ليتصدّق. إن كان عندك ما تحبّ أن تقدّمه لآخرتك، فابذله ما دمت قادرًا.",
            text = "",
            reference = "سورة المنافقون، الآية 10 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/63/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المنافقون 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura63-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C219", quran = true,
            title = "أنصت للقرآن",
            deed = "حين يُقرأ القرآن، أعطه سمعك. ومن أوضح مواضع الإنصات أن تصغي إلى قراءة إمامك في الصلاة الجهرية.",
            text = "",
            reference = "سورة الأعراف، الآية 204 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 204", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya204.html"),
            ),
        ))
        add(Remembrance(
            id = "C220", quran = true,
            title = "اسأل الله أن يعينك على شكره",
            deed = "حين تتذكّر نعمةً عليك أو على والديك، اسأل الله أن يعينك على شكرها بعمل يرضيه. هكذا جمع سليمان بين الشكر والعمل الصالح في دعائه.",
            text = "",
            reference = "سورة النمل، الآية 19 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/27/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النمل 19", "https://quran.ksu.edu.sa/tafseer/saadi/sura27-aya19.html"),
            ),
        ))
        add(Remembrance(
            id = "C221", quran = false,
            title = "أثقل ميزانك بحسن الخلق",
            deed = "من حُسن الخُلق أن تصبر على من يعيد سؤاله، وأن تُصلح خطأ من يعمل معك من غير أن تُهينه. لهذا اللطف وزنٌ في ميزانك يوم القيامة.",
            text = "ما شيء أثقل في ميزان المؤمن يوم القيامة من خُلُق حسن.",
            reference = "جامع الترمذي، 2002",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/42152",
        ))
        add(Remembrance(
            id = "C222", quran = true,
            title = "تأمّل نعمة الله في طعامك",
            deed = "في قطعة خبز تأكلها أثر مطر نزل وحبّ نبت. تأمّل كيف يسّر الله طعامك من الأرض حتى وصل إليك.",
            text = "",
            reference = "سورة عبس، الآية 24 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/80/text",
            sourceNote = "تدعو هذه الآية إلى النظر في الطعام، ثم تبيّن الآيات التالية المطر والزرع اللذين هيّأهما الله.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · عبس 24", "https://quran.ksu.edu.sa/tafseer/saadi/sura80-aya24.html"),
            ),
        ))
        add(Remembrance(
            id = "C223", quran = false,
            title = "شارك أهلك عمل البيت",
            deed = "سُئلت عائشة عن عمل النبي ﷺ في بيته فذكرت خدمته لأهله. شارك في إعداد الطعام أو ترتيبه أو تنظيف البيت.",
            text = "كان يكون في مهنة أهله",
            reference = "صحيح البخاري 676",
            attribution = "قالت عائشة رضي الله عنها",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/635",
            sourceNote = "هذا وصف عائشة رضي الله عنها لما رأته في البيت. وتذكر بقيّة الرواية أنه كان يخرج إلى الصلاة إذا حضرت.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/6700"),
            ),
        ))
        add(Remembrance(
            id = "C224", quran = false,
            title = "غطِّ الإناء",
            deed = "قبل أن تترك الطعام أو الشراب، غطِّ إناءه وأغلق وعاء الماء. هذا من الآداب التي علّمها النبي ﷺ لأهل البيوت.",
            text = "غطوا الإناء وأوكوا السقاء",
            reference = "صحيح مسلم 2012",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=2&mainId=17819",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/152246"),
            ),
        ))
        add(Remembrance(
            id = "C225", quran = true,
            title = "انصح بكلام يفهمه صاحبك",
            deed = "إذا أردت نصح صاحبك فاختر كلمات يفهمها، واسمع ما يشقّ عليه. قد تعينه جملة رفيقة أكثر من عتاب طويل.",
            text = "",
            reference = "سورة النحل، الآية 125 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 125", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya125.html"),
                DhikrSourceLink("قواعد قرآنية · وقولوا للناس حسنًا", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C226", quran = true,
            title = "لا تُبذّر مالك",
            deed = "قد تشتري أكثر مما تحتاج ثم ترمي ما اشتريت. اعرف حاجتك قبل الشراء، واحفظ المال لما ينفعك أو ينفع غيرك.",
            text = "",
            reference = "سورة الإسراء، الآية 27 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 27", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya27.html"),
            ),
        ))
        add(Remembrance(
            id = "C227", quran = true,
            title = "اعرض ما تُحسن حين يحتاج الناس إليه",
            deed = "حين احتاج الناس إلى من يحفظ أقواتهم، ذكر يوسف ما يُحسن من حفظ وعلم. إن كنت أهلًا لعمل يحتاجونه، فبيّن قدرتك عليه بصدق.",
            text = "",
            reference = "سورة يوسف، الآية 55 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/12/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يوسف 55", "https://quran.ksu.edu.sa/tafseer/saadi/sura12-aya55.html"),
            ),
        ))
        add(Remembrance(
            id = "C228", quran = true,
            title = "انسب الفضل إلى الله",
            deed = "حين ينجح عملك، تذكّر من وهبك القدرة وهيّأ لك أسبابه. حمدُ الله على توفيقه من شكر النعمة.",
            text = "",
            reference = "سورة القصص، الآية 78 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/28/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · القصص 78", "https://quran.ksu.edu.sa/tafseer/saadi/sura28-aya78.html"),
            ),
        ))
        add(Remembrance(
            id = "C229", quran = false,
            title = "تفقّه في دينك",
            deed = "تعلّم من دينك ما تحتاج إليه في شؤونك. فمن أراد أن يبيع مثلًا، ينفعه أن يعرف ما يحلّ له في البيع وما يحرُم عليه.",
            text = "من يرد الله به خيرًا يفقهه في الدين",
            reference = "صحيح البخاري 71",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/69",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/mWan7tar/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C230", quran = true,
            title = "أعطِ الزوجة مهرها عن طيب نفس",
            deed = "المهر حقّ للمرأة. أعطها إياه، ودع لها وحدها اختيار أن تهب شيئًا منه بطيب خاطر.",
            text = "",
            reference = "سورة النساء، الآية 4 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 4", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya4.html"),
            ),
        ))
        add(Remembrance(
            id = "C231", quran = true,
            title = "لا يُلهِك التنافس على الدنيا",
            deed = "قد يكفيك ما تملك، ثم تنشغل بطلب المزيد لأن غيرك يملك أكثر. انتبه لما يأخذه هذا السباق من وقتك وصلاتك وأهلك.",
            text = "",
            reference = "سورة التكاثر، الآية 1 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/102/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التكاثر 1", "https://quran.ksu.edu.sa/tafseer/saadi/sura102-aya1.html"),
            ),
        ))
        add(Remembrance(
            id = "C232", quran = true,
            title = "اجعل لك صلاة في الليل",
            deed = "اختر من ليلك وقتًا يتيسّر لك أن تصلّي فيه، ولو ركعتين. في هدوء الليل فرصة أن تقف بين يدي الله وتناجيه.",
            text = "",
            reference = "سورة الإسراء، الآية 79 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 79", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya79.html"),
            ),
        ))
        add(Remembrance(
            id = "C233", quran = true,
            title = "اسأل الله ذرّية طيّبة",
            deed = "دعا زكريّا ربّه أن يرزقه ذرية طيبة. من اشتاق إلى ولد فله أن يسأل الله ويجمع في دعائه بين الرزق والصلاح.",
            text = "",
            reference = "سورة آل عمران، الآية 38 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 38", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya38.html"),
            ),
        ))
        add(Remembrance(
            id = "C234", quran = false,
            title = "اترك الجدال ولو كنت محقًّا",
            deed = "إذا أوضحت ما عندك وصار كلّ طرف يريد أن يغلب الآخر، فدَع الجدال. بشّر النبي ﷺ من يتركه، ولو كان محقًّا، ببيت في الجنّة.",
            text = "أنا زعيم ببيت في رَبَض الجنّة لمن ترك المِراء وإن كان محقًّا.",
            reference = "سنن أبي داود، 4800",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/118458",
            sourceNote = "الرَّبَض هو أطراف الجنّة، والمِراء هو الجدال الذي يطلب فيه كلّ طرف الغلبة.",
        ))
        add(Remembrance(
            id = "C235", quran = true,
            title = "اشكر الله على سمعك وبصرك",
            deed = "بالسمع فهمت كلام من علّمك، وبالبصر عرفت طريقك. اشكر الله على نعم ألفتها منذ الصغر، واستعملها فيما ينفع.",
            text = "",
            reference = "سورة النحل، الآية 78 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 78", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya78.html"),
            ),
        ))
        add(Remembrance(
            id = "C236", quran = false,
            title = "أظهِر لطفلك حبّك",
            deed = "قبّل النبي ﷺ حفيده الحسن. احتضن طفلك وعبّر له عن محبتك بكلمة يسمعها أو قبلة يشعر بها.",
            text = "من لا يرحم لا يرحم",
            reference = "صحيح البخاري 5997",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5538",
        ))
        add(Remembrance(
            id = "C237", quran = false,
            title = "يسّر على من يتعلّم",
            deed = "إذا شرحت الوضوء لمن يتعلّمه أوّل مرّة، فأرِه كيف يتوضّأ ودعه يجرّب. صحّح له بهدوء، وابدأ بما يحتاجه الآن.",
            text = "يسروا ولا تعسروا",
            reference = "صحيح البخاري 69",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/67",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/pUdg3tMv?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C238", quran = true,
            title = "لا تسبّ ما يعبده غيرك",
            deed = "نهى الله عن سبّ ما يعبده غير المسلمين حتى لا يدفعهم ذلك إلى سبّ الله جهلًا. بيّن ما تؤمن به بأدب.",
            text = "",
            reference = "سورة الأنعام، الآية 109 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/6/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنعام 108", "https://quran.ksu.edu.sa/tafseer/saadi/sura6-aya108.html"),
            ),
        ))
        add(Remembrance(
            id = "C239", quran = true,
            title = "ضع زكاتك في أهلها",
            deed = "للزكاة مصارف بيّنها الله. تحرَّ أهلها أو سلّمها إلى من تثق بعلمه وأمانته في إيصالها.",
            text = "",
            reference = "سورة التوبة، الآية 60 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التوبة 60", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya60.html"),
            ),
        ))
        add(Remembrance(
            id = "C240", quran = true,
            title = "لا تأخذ حقًّا تعرف أنه لغيرك",
            deed = "قد يحكم أحد لك لأنه سمع حجّتك ولم يعرف الحقيقة كلّها. إذا كنت تعلم أن الحقّ لغيرك، فرُدّه إليه.",
            text = "",
            reference = "سورة البقرة، الآية 187 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 188", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya188.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC241() {
        add(Remembrance(
            id = "C241", quran = true,
            title = "لا تزكِّ نفسك",
            deed = "إذا أثنى الناس على صلاحك، فتذكّر أن الله أعلم بقلبك وعملك. دَع مدح نفسك واشتغل بما يحتاج إلى إصلاح.",
            text = "",
            reference = "سورة النجم، الآية 31 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/53/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النجم 32", "https://quran.ksu.edu.sa/tafseer/saadi/sura53-aya32.html"),
            ),
        ))
        add(Remembrance(
            id = "C242", quran = false,
            title = "بلّغ ما تعرفه بأمانة",
            deed = "إذا أحببت أن تنشر حديثًا أعجبك، فتثبّت من صحّته ولفظه. ثم انقله بأمانة، وميّز بين كلام النبي ﷺ وما فهمتَه أنت منه.",
            text = "بلغوا عني ولو آية",
            reference = "صحيح البخاري 3461",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/3202",
        ))
        add(Remembrance(
            id = "C243", quran = true,
            title = "احفظ للمرأة نصيبها من الميراث",
            deed = "نصيب المرأة في الميراث حقّ لها. لا تضغط على أختك لتتنازل عنه من أجل عادة في الأسرة أو خوفًا من كلام الناس.",
            text = "",
            reference = "سورة النساء، الآية 7 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 7", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya7.html"),
            ),
        ))
        add(Remembrance(
            id = "C244", quran = true,
            title = "ستُسأل عن النعيم",
            deed = "قد لا يخطر ببالك أن الماء الذي يطفئ عطشك من النعيم. حين تجده، تذكّر من رزقك إيّاه وأنه سيسألك عن نعمته.",
            text = "",
            reference = "سورة التكاثر، الآية 8 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/102/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التكاثر 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura102-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C245", quran = false,
            title = "أحسن الظنّ بالله",
            deed = "حين تتذكّر تقصيرك، تُب إلى الله وأنت ترجو أن يغفر لك. ومن آخر ما أوصى به النبي ﷺ أن يُحسن المؤمن الظنّ بربّه.",
            text = "لا يموتنّ أحدكم إلّا وهو يُحسن بالله الظنّ.",
            reference = "صحيح مسلم، 2877",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/4tOLkNj9",
        ))
        add(Remembrance(
            id = "C246", quran = true,
            title = "اسأل الله علمًا ينفعك",
            deed = "كلّما تعلّمت انفتح لك باب تجهله. اجعل من دعائك «ربّ زدني علمًا»، وارجع إلى أهل العلم فيما أشكل عليك.",
            text = "",
            reference = "سورة طه، الآية 111 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/20/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · طه 114", "https://quran.ksu.edu.sa/tafseer/saadi/sura20-aya114.html"),
            ),
        ))
        add(Remembrance(
            id = "C247", quran = true,
            title = "اعمل لآخرتك",
            deed = "اختيارك للآخرة يظهر في قراراتك العادية. قد تقدر على الاحتفاظ بمالٍ نسي صاحبه أن يطلبه، فتردّه إليه لأنك تريد أن تلقى الله وقد أدّيت الأمانة.",
            text = "",
            reference = "سورة الإسراء، الآية 19 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 19", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya19.html"),
            ),
        ))
        add(Remembrance(
            id = "C248", quran = true,
            title = "اشكر الله على سكنك",
            deed = "حين ترجع إلى بيت تجد فيه الراحة والستر، تذكّر نعمة السكن. قد يفتقد غيرك حتى مكانًا آمنًا يأوي إليه في آخر يومه.",
            text = "",
            reference = "سورة النحل، الآية 80 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 80", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya80.html"),
            ),
        ))
        add(Remembrance(
            id = "C249", quran = false,
            title = "تذكّر ما تحبّه في زوجتك",
            deed = "إذا ضايقك تصرّف من زوجتك فتحدّث عنه بإنصاف. وتذكّر ما تحبّه فيها من وفاء أو رحمة أو صبر، حتى لا تنسى الخير كلّه من أجل موقف واحد.",
            text = "إن كره منها خلقًا رضي منها آخر",
            reference = "صحيح مسلم 1469",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3071",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/23532"),
                DhikrSourceLink("قواعد قرآنية · وعاشروهنّ بالمعروف", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C250", quran = false,
            title = "راعِ حال الناس إذا أممتهم",
            deed = "كان النبي ﷺ يخفّف الصلاة إذا سمع بكاء الصبيّ رفقًا بأمّه. إذا أممت الناس فتذكّر أن وراءك أصحاب حاجات مختلفة.",
            text = "كراهية أن أشق على أمه",
            reference = "صحيح البخاري 707",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://dorar.net/h/7pMZDkii/osoul",
            sourceNote = "كان النبي ﷺ يدخل الصلاة يريد إطالتها ثم يخفّفها حين يسمع بكاء الطفل مراعاةً لأمّه.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/O3DLK3OX?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C251", quran = true,
            title = "لا تردّد تهمة سمعتها",
            deed = "القول في أعراض الناس أمر عظيم. مجرّد قولك «هكذا سمعت» لا يجعل نقل التهمة أمرًا هيّنًا.",
            text = "",
            reference = "سورة النور، الآية 15 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 15", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya15.html"),
            ),
        ))
        add(Remembrance(
            id = "C252", quran = true,
            title = "أدِّ زكاة مالك",
            deed = "إذا وجبت الزكاة في مالك، فاحسبها وأوصلها إلى مستحقّيها. إن جهلت كيف تحسبها، فاسأل من يعلم حتى تؤدّيها كاملة.",
            text = "",
            reference = "سورة البقرة، الآية 42 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 43", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya43.html"),
            ),
        ))
        add(Remembrance(
            id = "C253", quran = true,
            title = "احفظ كرامة من تدير ماله",
            deed = "إذا تولّيت مال إنسان يحتاج إلى من يعينه على تدبيره، فوفّر له حاجته وكلّمه باحترام. حاجته إليك لا تُبيح لك إحراجه.",
            text = "",
            reference = "سورة النساء، الآية 5 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 5", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya5.html"),
            ),
        ))
        add(Remembrance(
            id = "C254", quran = true,
            title = "امشِ بتواضع",
            deed = "قد يظهر الكِبر في طريقة مشيك وإعراضك عمّن يسلّم عليك. امشِ بتواضع وأقبل على الناس، مهما كانت مكانتك بينهم.",
            text = "",
            reference = "سورة الإسراء، الآية 37 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإسراء 37", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya37.html"),
            ),
        ))
        add(Remembrance(
            id = "C255", quran = false,
            title = "زُر من تحبّ في الله",
            deed = "قد تمضي شهور ولا تلقى صاحبك إلا حين تحتاج إليه. زُره مرّة لمجرّد أنك تحبّه في الله، كما فعل الرجل الذي بشّره المَلَك بمحبّة الله له.",
            text = "فإنّي رسول الله إليك بأنّ الله قد أحبّك كما أحببته فيه.",
            reference = "صحيح مسلم، 2567",
            attribution = "من حديث النبي ﷺ في بشارة المَلَك لمن زار أخاه",
            sourceUrl = "https://dorar.net/h/JC28ic24",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · الأدب مع الأصحاب", "https://ketabonline.com/ar/books/1199"),
            ),
        ))
        add(Remembrance(
            id = "C256", quran = false,
            title = "اجعل لك وِردًا يوميًا من القرآن",
            deed = "اختر من القرآن ما تستطيع قراءته كلّ يوم، ولو بضع آيات. واجعل له وقتًا يسهل عليك أن تحافظ عليه.",
            text = "من نام عن حزبه أو عن شيء منه، فقرأه فيما بين صلاة الفجر وصلاة الظهر، كُتب له كأنّما قرأه من الليل.",
            reference = "صحيح مسلم، 747",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/23623",
            sourceNote = "الحزب هنا ما اعتاد المسلم أن يقرأه أو يصلّيه ليلًا. وأورد النووي هذا الحديث في كتاب تلاوة القرآن من «الأذكار».",
            sourceLinks = listOf(
                DhikrSourceLink("الأذكار للنووي · كتاب تلاوة القرآن", "https://d1.islamhouse.com/data/ar/ih_books/single_01/ar_AnNawawia_Supplications.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C257", quran = true,
            title = "اطمئنّ إلى عدل الله",
            deed = "قد يضيع حقّك في الدنيا ولا تجد من ينصفك. الله يضع موازين العدل يوم القيامة، ويعلم من أمرك ما خفي على الناس.",
            text = "",
            reference = "سورة الأنبياء، الآية 47 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/21/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنبياء 47", "https://quran.ksu.edu.sa/tafseer/saadi/sura21-aya47.html"),
            ),
        ))
        add(Remembrance(
            id = "C258", quran = false,
            title = "لا تُعذّب نفسك بكلمة «لو»",
            deed = "إذا فاتك أمر، فتعلّم ممّا حصل وخذ بما ينفعك بعده. وتجنّب أن تبقى أسير قولك «لو فعلت كذا لما حدث هذا».",
            text = "وإن أصابك شيء فلا تقل: لو أنّي فعلت كان كذا وكذا، ولكن قل: قَدَرُ الله وما شاء فعل.",
            reference = "صحيح مسلم، 2664",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/Ov16uqG0",
            sourceNote = "المقصود ترك التحسّر والاعتراض على القدر بعد المصيبة. وتعلّم ما ينفع من التجربة يدخل في الحرص على ما ينفع.",
        ))
        add(Remembrance(
            id = "C259", quran = true,
            title = "اعترف بخطئك",
            deed = "قال يونس عليه السلام لربّه «إنّي كنت من الظالمين». إذا أخطأت، فسمِّ خطأك بصدق واسأل الله أن يغفر لك ويعينك على إصلاحه.",
            text = "",
            reference = "سورة الأنبياء، الآية 86 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/21/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنبياء 87", "https://quran.ksu.edu.sa/tafseer/saadi/sura21-aya87.html"),
            ),
        ))
        add(Remembrance(
            id = "C260", quran = false,
            title = "نعيم الجنّة يُنسي تعب الدنيا",
            deed = "حين يطول بك الألم، ارجُ ما عند الله. أخبر النبي ﷺ أن أشدّ الناس بؤسًا في الدنيا من أهل الجنّة يذوق من نعيمها ما يُنسيه كلّ شدّة مرّت به.",
            text = "يا ابن آدم، هل رأيت بؤسًا قطّ؟ هل مرّ بك شدّة قطّ؟ فيقول: لا والله يا ربّ، ما مرّ بي بؤس قطّ، ولا رأيت شدّة قطّ.",
            reference = "صحيح مسلم، 2807",
            attribution = "من حديث النبي ﷺ عن أشدّ أهل الجنّة بؤسًا في الدنيا",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=20062",
            sourceLinks = listOf(
                DhikrSourceLink("نص الحديث وشرحه · الدرر السنيّة", "https://dorar.net/hadith/sharh/20643"),
            ),
        ))
        add(Remembrance(
            id = "C261", quran = false,
            title = "لا تنظر داخل بيت غيرك",
            deed = "إذا فُتح لك الباب فانتظر أن يُؤذن لك. قد يقف صاحب البيت ليكلّمك، وأهله في الداخل لا يعلمون أنك تراهم.",
            text = "إنّما جُعل الاستئذان من أجل البصر.",
            reference = "صحيح البخاري، 6241",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/dMhkKBHg/osoul",
        ))
        add(Remembrance(
            id = "C262", quran = false,
            title = "أكرم ضيفك بما تيسّر",
            deed = "رحّب بضيفك وأجلسه حيث يرتاح، وقدّم له مما تأكل. قد يجد في ترحيبك واهتمامك به من الإكرام ما يبقى في نفسه بعد الزيارة.",
            text = "فليكرم ضيفه",
            reference = "صحيح البخاري 6018",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/5437",
        ))
        add(Remembrance(
            id = "C263", quran = false,
            title = "أحسن قضاء الدَّين",
            deed = "عندما تردّ ما اقترضت، اشكر صاحبه وأدِّ إليه حقّه بطيب نفس. ومن الإحسان زيادة تتبرّع بها عند الوفاء من غير شرط أو اتّفاق.",
            text = "إن خياركم أحسنكم قضاء",
            reference = "صحيح البخاري 2393",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=1&mainId=3869",
            sourceNote = "قضى النبي ﷺ دَينًا بأفضل مما أخذ عن طِيب نفس. محلّ الاستدلال زيادة متبرَّع بها عند الوفاء.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/oR9EItf4/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C264", quran = true,
            title = "دافع عن عرض أخيك",
            deed = "إذا اتُّهم غائب في عرضه بغير بيّنة، فقل لمن يروي التهمة إنّها لا تجوز. قد تكفي كلمة منك لتمنع المجلس من ظلم إنسان غائب.",
            text = "",
            reference = "سورة النور، الآية 12 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceNote = "نزلت الآيات في حادثة الإفك، وعلّمت المؤمنين كيف يتعاملون مع التهمة حين يسمعونها لأول مرة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الآية · النور 12", "https://surahquran.com/aya-tafsir-12-24.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC265() {
        add(Remembrance(
            id = "C265", quran = false,
            title = "لا تُكثر من الحلف في البيع",
            deed = "حين يسألك المشتري عن سلعتك، أخبره بما تعرف عنها. كثرة الحلف قد تقنعه بالشراء، لكنها تمحق بركة البيع.",
            text = "إيّاكم وكثرة الحلف في البيع، فإنّه يُنفِّق ثم يمحق.",
            reference = "صحيح مسلم، 1607",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=16439",
            sourceNote = "حذّر النبي ﷺ من كثرة الحلف ولو كان البائع صادقًا.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/17215"),
            ),
        ))
        add(Remembrance(
            id = "C266", quran = false,
            title = "أحسن إلى بناتك",
            deed = "قسمت أمّ تمرةً بين ابنتيها، فذكر النبي ﷺ فضل الإحسان إلى البنات. حتى ما تقدّمه لابنتك من طعام أو حنان له قدر عند الله.",
            text = "من يلي من هذه البنات شيئًا فأحسن إليهنّ، كنّ له سترًا من النار.",
            reference = "صحيح البخاري، 5995",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/UirCxz1B/osoul",
            sourceNote = "روت عائشة رضي الله عنها ما فعلته الأمّ، ثم نقلت قول النبي ﷺ في فضل الإحسان إلى البنات.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/h/UirCxz1B"),
            ),
        ))
        add(Remembrance(
            id = "C267", quran = true,
            title = "اكظم غيظك",
            deed = "قد تكتب ردًّا قاسيًا وأنت غاضب. اترك الرسالة من غير إرسال حتى تهدأ وتختار الكلام الذي ترضاه.",
            text = "",
            reference = "سورة آل عمران، الآية 134 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 134", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya134.html"),
            ),
        ))
        add(Remembrance(
            id = "C268", quran = false,
            title = "أعِن صاحبك على التوبة",
            deed = "إذا عاد صاحبك إلى ذنب يجاهده، فلا تقل له «أنت لا تصلح». ذكّره بإمكان التوبة وساعده فيما يبعده عن الذنب.",
            text = "لا تكونوا عون الشيطان على أخيكم.",
            reference = "صحيح البخاري، 6781",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/EJWqPqet/osoul",
        ))
        add(Remembrance(
            id = "C269", quran = false,
            title = "اترك ما لا يعنيك",
            deed = "إذا قال لك زميل إنّه غاب لأمر عائلي، فتمنَّ له الخير. ودَع له أن يختار ما يحبّ أن يخبرك به عن أهله.",
            text = "من حسن إسلام المرء تركه ما لا يعنيه.",
            reference = "جامع الترمذي، 2317 · حسّنه النووي",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/KomFc8iM",
            sourceNote = "من أمثلة ما لا يعني الإنسان أن يسأل عن شأن غيره لمجرّد الفضول.",
        ))
        add(Remembrance(
            id = "C270", quran = true,
            title = "ستجد ما نسيتَ من عملك",
            deed = "قد تنسى كلمةً جرحت بها أحدًا منذ سنين، وهي في كتابك. ما دمت تستطيع إصلاح ما مضى، فاعتذر وردّ الحقّ إلى صاحبه.",
            text = "",
            reference = "سورة الكهف، الآية 48 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 49", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya49.html"),
                DhikrSourceLink("رقائق القرآن · للاستزادة في استحضار الآخرة", "https://ketabonline.com/ar/books/45059"),
            ),
        ))
        add(Remembrance(
            id = "C271", quran = false,
            title = "لا تلعن الناس",
            deed = "إذا أغضبك أحد، فقل له ما أزعجك من غير أن تلعنه أو تسبّه.",
            text = "ليس المؤمن بالطعّان ولا اللعّان ولا الفاحش ولا البذيء.",
            reference = "جامع الترمذي، 1977",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/MTknRkd6/osoul",
            sourceNote = "اللعن دعاء بالطرد من رحمة الله.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/35492"),
            ),
        ))
        add(Remembrance(
            id = "C272", quran = true,
            title = "تذكّر ما تحمّلته أمّك من أجلك",
            deed = "يذكّر القرآن بمشقّة الحمل والولادة. اشكر أمّك على ما تحمّلت، واسأل الله أن يعينك على شكر نعمته عليك وعلى والديك.",
            text = "",
            reference = "سورة الأحقاف، الآية 14 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/46/text",
            sourceNote = "يربط دعاء الآية بين شكر نعمة الله على الإنسان وعلى والديه، والعمل الذي يرضاه، وصلاح الذرّيّة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأحقاف 15", "https://quran.ksu.edu.sa/tafseer/saadi/sura46-aya15.html"),
            ),
        ))
        add(Remembrance(
            id = "C273", quran = false,
            title = "لا تكلّف أحدًا فوق طاقته",
            deed = "راعِ قدرة من تطلب منه عملًا. فإن كان الحمل ثقيلًا عليه، فاحمل معه أو وفّر له من يساعده.",
            text = "ولا تكلّفوهم ما يغلبهم، فإن كلّفتموهم فأعينوهم عليه.",
            reference = "صحيح مسلم، 1661",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=16673",
            sourceNote = "ورد الحديث في حقّ المملوك، ومن الرفق اليوم مراعاة قدرة من توكل إليه عملًا.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/89125"),
            ),
        ))
        add(Remembrance(
            id = "C274", quran = true,
            title = "الجأ إلى الله واشكره إذا نجّاك",
            deed = "ادعُ الله في الرخاء كما تدعوه في الشدّة. وإذا كشف عنك ما تخاف، فتذكّر فضله واحمده على نجاتك.",
            text = "",
            reference = "سورة العنكبوت، الآية 65 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/29/text",
            sourceNote = "تصف آية العنكبوت قومًا أخلصوا الدعاء لله في البحر، ثم أشركوا بعد النجاة. وتذكر سورة الروم من يرجع إلى الشرك بعد أن يذيقه الله من رحمته.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · العنكبوت 65", "https://quran.ksu.edu.sa/tafseer/saadi/sura29-aya65.html"),
                DhikrSourceLink("تفسير السعدي · الروم 33", "https://quran.ksu.edu.sa/tafseer/saadi/sura30-aya33.html"),
                DhikrSourceLink("تفسير السعدي · الروم 34", "https://quran.ksu.edu.sa/tafseer/saadi/sura30-aya34.html"),
            ),
        ))
        add(Remembrance(
            id = "C275", quran = false,
            title = "احتسب نفقة أهلك",
            deed = "قد تشتري حاجات البيت كلّ أسبوع ولا يخطر ببالك أجرها. تذكّر أن من أعظم النفقة أجرًا ما تنفقه على أهلك.",
            text = "أعظمها أجرًا الذي أنفقته على أهلك",
            reference = "صحيح مسلم 995",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/1661",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/20587"),
            ),
        ))
        add(Remembrance(
            id = "C276", quran = false,
            title = "اقرأ سورة البقرة في بيتك",
            deed = "أخبر النبي ﷺ بفضل قراءة سورة البقرة في البيت. اجعل لأهل بيتك نصيبًا من سماع القرآن وقراءته فيه.",
            text = "إن الشيطان ينفر من البيت الذي تقرأ فيه سورة البقرة",
            reference = "صحيح مسلم 780",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/1300",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/4U6glTP5/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C277", quran = true,
            title = "قل الحقّ بوضوح",
            deed = "إذا سُئلت عمّا جرى، فلا تخفِ جزءًا يُغيّر فهم السامع للقصة. قل ما تعرفه بصدق، ولو لم يكن في صالحك.",
            text = "",
            reference = "سورة الأحزاب، الآية 70 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/33/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأحزاب 70", "https://quran.ksu.edu.sa/tafseer/saadi/sura33-aya70.html"),
            ),
        ))
        add(Remembrance(
            id = "C278", quran = true,
            title = "لا تكتم الشهادة",
            deed = "إذا كان حقّ إنسان يتوقّف على واقعة شهدتها، فلا تخفِ ما تعرفه. قل ما رأيت بأمانة.",
            text = "",
            reference = "سورة البقرة، الآية 282 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 283", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya283.html"),
            ),
        ))
        add(Remembrance(
            id = "C279", quran = true,
            title = "اصدق في نيّتك ولو منعك العذر",
            deed = "قد ترغب في عمل صالح ثم يمنعك مرض أو عجز عن النفقة. يعلم الله عذرك وصدقك، فافعل من الخير ما تستطيع.",
            text = "",
            reference = "سورة التوبة، الآية 92 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceNote = "تتحدّث الآية عن أصحاب الأعذار في الخروج مع المسلمين، وتذكر صدق نصحهم لله ورسوله. المثال في البطاقة تطبيق لهذا المعنى.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التوبة 91", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya91.html"),
            ),
        ))
        add(Remembrance(
            id = "C280", quran = true,
            title = "اصبر واعفُ",
            deed = "قد تقدر على أن تأخذ حقّك وتجد أن العفو يصلح ما بينك وبين صاحبك. من عزم الأمور أن تصبر وتصفح وأنت قادر على الردّ.",
            text = "",
            reference = "سورة الشورى، الآية 40 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/42/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشورى 43", "https://quran.ksu.edu.sa/tafseer/saadi/sura42-aya43.html"),
            ),
        ))
        add(Remembrance(
            id = "C281", quran = false,
            title = "لا تحتقر أحدًا",
            deed = "قد تخاطب مديرك بأدب، ثم ترفع صوتك على عامل النظافة. أعطِ كلًّا منهما الاحترام نفسه، فمهنة الإنسان وماله لا يحدّدان قدره.",
            text = "بحسْبِ امرئٍ من الشرّ أن يَحقِرَ أخاه المسلم.",
            reference = "صحيح مسلم، 2564",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/17124",
            sourceNote = "جاء التحذير من احتقار المسلم في حديث يذكّر بحقّ الأخوّة ويبيّن أن التقوى محلّها القلب.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح النووي على صحيح مسلم", "https://www.islamweb.net/ar/library/content/53/7550/?idfrom=&idto=&start="),
            ),
        ))
        add(Remembrance(
            id = "C282", quran = true,
            title = "ارفق باليتيم",
            deed = "إذا تكلّم طفل فقد أباه، فأصغِ إليه وخذ شكواه بجدّية. ومن الرفق به أن تحفظ حقّه إذا حاول أحد استضعافه.",
            text = "",
            reference = "سورة الضحى، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/93/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الضحى 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura93-aya9.html"),
            ),
        ))
        add(Remembrance(
            id = "C283", quran = true,
            title = "كلّ ما تقوله وتفعله مكتوب في كتابك",
            deed = "يوم القيامة تقرأ كتابك وتجد فيه ما قلت وما فعلت. كلمة طيّبة قلتها لإنسان، ومعروف صنعته ثم نسيته، كلّ ذلك مكتوب.",
            text = "",
            reference = "سورة الإسراء، الآية 14 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/17/text",
            sourceNote = "بيّن ابن كثير في تفسير الآية السابقة أن الإنسان يجد عمله مجموعًا في كتاب مفتوح يوم القيامة. وفي سورة ق بيان أن ما يلفظه الإنسان من قول عليه رقيب.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن كثير · الإسراء 13", "https://quran.ksu.edu.sa/tafseer/katheer/sura17-aya13.html"),
                DhikrSourceLink("تفسير السعدي · الإسراء 14", "https://quran.ksu.edu.sa/tafseer/saadi/sura17-aya14.html"),
                DhikrSourceLink("تفسير الطبري · ق 18", "https://quran.ksu.edu.sa/tafseer/tabary/sura50-aya18.html"),
            ),
        ))
        add(Remembrance(
            id = "C284", quran = false,
            title = "تذكّر ذنوبك واستغفر الله",
            deed = "إذا تذكّرت ذنبًا تندم عليه، فقل من قلبك «يا ربّ، أخطأت فاغفر لي». ارجُ رحمة الله واعزم على ترك ذلك الذنب.",
            text = "وأبوءُ لك بذنبي، فاغفر لي، فإنّه لا يغفر الذنوب إلّا أنت.",
            reference = "صحيح البخاري، 6306",
            attribution = "من دعاء سيّد الاستغفار الذي علّمه النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=9775",
            sourceNote = "شرح ابن حجر أن «أبوء لك بذنبي» تعني أن العبد يعترف لله بذنبه. وفي الدعاء يأتي طلب المغفرة بعد هذا الاعتراف.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر · فتح الباري، باب أفضل الاستغفار", "https://sunna.alifta.gov.sa/BookToc/ViewServicePage?bookId=34&mainId=354186"),
            ),
        ))
        add(Remembrance(
            id = "C285", quran = true,
            title = "ادعُ لمن سبقك بالإيمان",
            deed = "ربما تعلّمت آية أو خُلقًا على يد إنسان رحل عن الدنيا. تذكّره بالدعاء، واسأل الله المغفرة لمن سبقوك إلى الإيمان.",
            text = "",
            reference = "سورة الحشر، الآية 10 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/59/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحشر 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura59-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C286", quran = false,
            title = "ستُبعث على ما متّ عليه",
            deed = "من رحل عن الدنيا بُعث على الحال التي مات عليها. الزم ما تحبّ أن تلقى الله عليه، واسأله حسن الخاتمة.",
            text = "يُبعث كلّ عبد على ما مات عليه.",
            reference = "صحيح مسلم، 2878",
            attribution = "من حديث رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/152121",
        ))
        add(Remembrance(
            id = "C287", quran = true,
            title = "توكّل على الله في رزقك",
            deed = "اسعَ لرزقك بطريق حلال، وتعلّق بالله حين تتأخّر عليك الفرصة. يعلم الله حاجتك وقد يرزقك من حيث لا تتوقّع.",
            text = "",
            reference = "سورة الطلاق، الآية 3 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/65/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الطلاق 3", "https://quran.ksu.edu.sa/tafseer/saadi/sura65-aya3.html"),
            ),
        ))
        add(Remembrance(
            id = "C288", quran = false,
            title = "أعطِ العامل أجره كاملًا",
            deed = "من أنهى العمل الذي استأجرته له يستحقّ الأجر المتفق عليه. لا تستغلّ حاجته أو ضعف قدرته على المطالبة بحقّه.",
            text = "ورجل استأجر أجيرًا فاستوفى منه ولم يعطه أجره",
            reference = "صحيح البخاري 2227",
            attribution = "من الحديث القدسي",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2075",
        ))
    }

    private fun MutableList<Remembrance>.addC289() {
        add(Remembrance(
            id = "C289", quran = false,
            title = "لا تجاهر بالمعصية",
            deed = "إذا وقعت في ذنب وسترك الله، فاستغفره وتُب إليه. واحفظ ستره عليك حتى حين يتفاخر أصحابك بما فعلوا.",
            text = "كلّ أمّتي معافًى إلّا المجاهرين.",
            reference = "صحيح البخاري، 6069",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5608",
            sourceNote = "ضرب النبي ﷺ مثلًا بمن يستره الله في الليل ثم يخبر الناس في الصباح بما فعل.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث", "https://dorar.net/hadith/sharh/151163"),
            ),
        ))
        add(Remembrance(
            id = "C290", quran = false,
            title = "لا تدعُ على أولادك",
            deed = "إذا أغضبك ولدك، فاحذر أن تدعو عليه بكلمة تندم عليها. قل له «هداك الله»، وبيّن له بهدوء كيف يصلح خطأه.",
            text = "لا تدعوا على أنفسكم، ولا تدعوا على أولادكم.",
            reference = "سنن أبي داود، 1532",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://hadithprophet.com/hadith-1309.html",
            sourceNote = "نهى النبي ﷺ عن الدعاء على الأولاد، وذكّر بأن الدعاء قد يوافق ساعة إجابة.",
            sourceLinks = listOf(
                DhikrSourceLink("تخريج الحديث", "https://dorar.net/h/DUIOip6T/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C291", quran = true,
            title = "أوفِ الكيل والوزن",
            deed = "من يشتري منك يستحقّ الكمية التي دفع ثمنها. تحقّق من ميزانك كما تحبّ أن يفعل من يبيع لك.",
            text = "",
            reference = "سورة المطففين، الآية 3 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/83/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المطففين 3", "https://quran.ksu.edu.sa/tafseer/saadi/sura83-aya3.html"),
                DhikrSourceLink("قواعد قرآنية · ولا تبخسوا الناس أشياءهم", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf"),
            ),
        ))
        add(Remembrance(
            id = "C292", quran = true,
            title = "بادر إلى فعل الخير",
            deed = "قد ترى باب معروف لا ينتبه إليه من حولك. كن أنت من يفتحه، كأن ترافق محتاجًا لإنهاء معاملة يصعب عليه فهمها.",
            text = "",
            reference = "سورة الحج، الآية 75 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/22/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحج 77", "https://quran.ksu.edu.sa/tafseer/saadi/sura22-aya77.html"),
            ),
        ))
        add(Remembrance(
            id = "C293", quran = true,
            title = "اتقِ الله بما تستطيع",
            deed = "إذا أضعفك المرض عن عبادة، فاسأل كيف تؤدّيها بحسب استطاعتك. الله أعلم بقدرتك وبما تبذل من جهد.",
            text = "",
            reference = "سورة التغابن، الآية 16 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/64/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التغابن 16", "https://quran.ksu.edu.sa/tafseer/saadi/sura64-aya16.html"),
            ),
        ))
        add(Remembrance(
            id = "C294", quran = false,
            title = "انظر إلى من هو أقلّ منك في الدنيا",
            deed = "حين يضيق صدرك لأن غيرك يملك أكثر، تذكّر من يفتقد شيئًا تجده كلّ يوم. هكذا ترى قيمة ما رزقك الله.",
            text = "انظروا إلى من أسفل منكم، ولا تنظروا إلى من هو فوقكم، فهو أجدر أن لا تزدروا نعمة الله.",
            reference = "صحيح مسلم، 2963",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/9052",
        ))
        add(Remembrance(
            id = "C295", quran = true,
            title = "لا تنهر من يسألك",
            deed = "قد تضطر إلى ردّ طلب محتاج. قل له برفق إنك لا تقدر، واحفظ كرامته حتى في اعتذارك.",
            text = "",
            reference = "سورة الضحى، الآية 10 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/93/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الضحى 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura93-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C296", quran = true,
            title = "اعتنِ بالقلب الذي تلقى الله به",
            deed = "ينفعك يوم القيامة أن تلقى الله بقلب سليم. أخلص له عبادتك، وانتبه لما يستقرّ في قلبك من كِبر أو حقد، وجاهد نفسك على تركه.",
            text = "",
            reference = "سورة الشعراء، الآية 89 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/26/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشعراء 89", "https://quran.ksu.edu.sa/tafseer/saadi/sura26-aya89.html"),
            ),
        ))
        add(Remembrance(
            id = "C297", quran = true,
            title = "بذكر الله يطمئنّ القلب",
            deed = "قد يبقى ما يشغلك بلا جواب. تذكّر وأنت تقرأ القرآن أو تدعو أن الله يعلم حالك ويسمعك، واستمدّ من قربه طمأنينة قلبك.",
            text = "",
            reference = "سورة الرعد، الآية 29 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/13/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الرعد 28", "https://quran.ksu.edu.sa/tafseer/saadi/sura13-aya28.html"),
            ),
        ))
        add(Remembrance(
            id = "C298", quran = true,
            title = "اسأل الله قبول عملك",
            deed = "دعا إبراهيم وإسماعيل بالقبول وهما يرفعان قواعد البيت. وبعد عمل الخير، قل بقلب صادق «ربّنا تقبّل منّا».",
            text = "",
            reference = "سورة البقرة، الآية 126 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 127", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya127.html"),
            ),
        ))
        add(Remembrance(
            id = "C299", quran = false,
            title = "لا تكذب لتُضحك الناس",
            deed = "إذا حكيت لأصحابك موقفًا طريفًا، فاحكِه كما وقع. لا تنسب إلى أحد كلامًا لم يقله حتى تضحك المجموعة.",
            text = "ويلٌ للذي يُحدِّث فيكذب ليُضحك به القوم، ويلٌ له، ويلٌ له.",
            reference = "سنن أبي داود، 4990",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/abudawud/4338",
            sourceNote = "خصّ الحديث بالتحذير من يروي الكذب ليُضحك من حوله.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث", "https://dorar.net/hadith/sharh/43864"),
            ),
        ))
        add(Remembrance(
            id = "C300", quran = false,
            title = "حافظ على الفرائض",
            deed = "الصلوات الخمس وصيام رمضان من أحبّ ما تتقرّب به إلى الله. اجعل ما أوجبه عليك أساس عبادتك، وزد عليه من النوافل ما تيسّر.",
            text = "وما تقرّب إليّ عبدي بشيء أحبّ إليّ ممّا افترضت عليه",
            reference = "صحيح البخاري 6502",
            attribution = "قال الله تعالى في الحديث القدسي",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/6337",
            sourceNote = "يبيّن ابن حجر أن أحبّ ما يتقرّب به العبد إلى الله أداء ما أوجبه عليه، وأن النوافل تكمّل الفرائض. ويوضّح ابن رجب أن ذلك يشمل أداء الواجبات وترك ما حرّم الله، ويذكر من أمثلته الصلاة والعدل بين الأولاد.",
            sourceLinks = listOf(
                DhikrSourceLink("ابن حجر، فتح الباري، شرح حديث الولاية", "https://sunna.alifta.gov.sa/BookToc/ViewServicePage?BookID=34&mainId=354480"),
                DhikrSourceLink("ابن رجب، جامع العلوم والحكم، شرح الحديث الثامن والثلاثين", "https://www.islamweb.net/ar/library/content/81/209/?idfrom=&idto=&start="),
            ),
        ))
        add(Remembrance(
            id = "C301", quran = false,
            title = "يسّر على من ندم على الشراء",
            deed = "قد يعود إليك مشترٍ لأنّه تسرّع ولا يحتمل ثمن ما اشترى. إن رضيت أن تردّ له ماله وتأخذ سلعتك، فهذا من الإحسان الذي رغّب فيه النبي ﷺ.",
            text = "من أقال مسلمًا أقاله الله عثرته.",
            reference = "سنن أبي داود، 3460",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://dorar.net/h/2Uy0YwC1",
            sourceNote = "الإقالة أن يرضى الطرفان بفسخ البيع وإرجاع العوضين.",
        ))
        add(Remembrance(
            id = "C302", quran = false,
            title = "اعدل بين القويّ والضعيف",
            deed = "إذا وقع الخطأ نفسه من صاحب نفوذ ومن إنسان لا يملك من يدافع عنه، فلا تتغاضَ عن الأوّل وتعاقب الثاني. لكلٍّ منهما حقّ العدل.",
            text = "إنما أهلك الذين قبلكم أنهم كانوا إذا سرق فيهم الشريف تركوه وإذا سرق فيهم الضعيف أقاموا عليه الحدّ",
            reference = "صحيح البخاري 3475",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/3216",
        ))
        add(Remembrance(
            id = "C303", quran = true,
            title = "أنصف من تكره",
            deed = "قد يكون الذي تختلف معه محقًّا في شكوى يشهدها الناس. قل ما تعرفه بإنصاف، ولو عاد الحقّ إلى شخص لا تحبّه.",
            text = "",
            reference = "سورة المائدة، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C304", quran = false,
            title = "اطلب السماح ممّن ظلمت",
            deed = "إذا جرحت أحدًا بكلمة، فقل له بصدق «أخطأت في حقّك، فسامحني». وإن أخذت شيئًا من ماله بغير حقّ، فرُدّه إليه.",
            text = "مَن كانت له مظلمة لأخيه من عِرضه أو شيء فليتحلّله منه اليوم، قبل أن لا يكون دينار ولا درهم.",
            reference = "صحيح البخاري، 2449",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2269",
            sourceNote = "معنى «فليتحلّله» أن يطلب عفو صاحب الحقّ. ويذكّر النبي ﷺ بأن حقوق الناس يوم القيامة تُقضى بالحسنات والسيّئات.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/16324"),
            ),
        ))
        add(Remembrance(
            id = "C305", quran = true,
            title = "سابق إلى المعروف",
            deed = "حين يسبقك غيرك إلى فعل طيّب، فافرح له والتمس خيرًا تفعله أنت أيضًا. أجمل المنافسة ما ازداد به نفع الناس.",
            text = "",
            reference = "سورة البقرة، الآية 147 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 148", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya148.html"),
            ),
        ))
        add(Remembrance(
            id = "C306", quran = true,
            title = "لا تتبع كلّ ما تهواه نفسك",
            deed = "قد تجد في نقل عيب من تكره لذّة، وتُقنع نفسك بأنك تحكي الحقيقة. راجع قصدك، واستعن بالله على ترك ما تعلم أنه يكرهه.",
            text = "",
            reference = "سورة يوسف، الآية 53 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/12/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يوسف 53", "https://quran.ksu.edu.sa/tafseer/saadi/sura12-aya53.html"),
            ),
        ))
        add(Remembrance(
            id = "C307", quran = false,
            title = "سمِّ الله قبل الأكل",
            deed = "علّم النبي ﷺ غلامًا صغيرًا أن يذكر اسم الله ويأكل بيمينه ومما يليه. علّم هذه الآداب لأهل مائدتك برفق.",
            text = "يا غلام سم الله وكل بيمينك وكل مما يليك",
            reference = "صحيح البخاري 5376",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4957",
            sourceNote = "خاطب النبي ﷺ عمر بن أبي سلمة وهو غلام يأكل معه، فجمع له ثلاثة آداب للمائدة في كلمات قليلة.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://hadeethenc.com/ar/browse/hadith/58120"),
            ),
        ))
        add(Remembrance(
            id = "C308", quran = true,
            title = "راعِ مصلحة اليتيم في بيته",
            deed = "قد يعيش اليتيم مع أبنائك ويأكل معهم. اجعل رعايته وما تنفقه من ماله لصالحه، وعامله كأخ من أهلك.",
            text = "",
            reference = "سورة البقرة، الآية 218 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 220", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya220.html"),
            ),
        ))
        add(Remembrance(
            id = "C309", quran = true,
            title = "سارع إلى مغفرة الله",
            deed = "قد ترى أن الاعتذار عن خطأ أو ترك ذنب يحتمل الانتظار. تذكّر أن الله دعانا إلى المسارعة إلى مغفرته، وبادر بما تقدر عليه.",
            text = "",
            reference = "سورة آل عمران، الآية 133 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 133", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya133.html"),
            ),
        ))
        add(Remembrance(
            id = "C310", quran = true,
            title = "تذكّر مشيئة الله حين تخطّط",
            deed = "رتّب لما تريد فعله غدًا، وقل «إن شاء الله» وأنت تعنيها. لك أن تعزم وتستعدّ، والأمر في تمامه لله.",
            text = "",
            reference = "سورة الكهف، الآية 24 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 24", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya24.html"),
            ),
        ))
        add(Remembrance(
            id = "C311", quran = true,
            title = "اسأل الله الوقاية من النار",
            deed = "من دعاء أهل الإيمان أن يغفر الله لهم ويقيهم عذاب النار. اجعل لآخرتك نصيبًا مما تسأل.",
            text = "",
            reference = "سورة آل عمران، الآية 16 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 16", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya16.html"),
            ),
        ))
        add(Remembrance(
            id = "C312", quran = true,
            title = "الدنيا أقصر ممّا تظنّ",
            deed = "حين يرى الناس الساعة تبدو أعمار الدنيا كأنها بعض يوم. تذكّر قصرها حين يطول انشغالك بما تملك أو بما يقوله الناس عنك.",
            text = "",
            reference = "سورة النازعات، الآية 45 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/79/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النازعات 46", "https://quran.ksu.edu.sa/tafseer/saadi/sura79-aya46.html"),
                DhikrSourceLink("رقائق القرآن · للاستزادة في استحضار الآخرة", "https://ketabonline.com/ar/books/45059"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC313() {
        add(Remembrance(
            id = "C313", quran = true,
            title = "اعبد الله وحده",
            deed = "سورة الإخلاص تعرّفك بربّك الواحد. وجّه عبادتك ودعاءك إليه وأفرده بما لا يكون إلا له.",
            text = "",
            reference = "سورة الإخلاص، الآية 1 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/112/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الإخلاص 1", "https://quran.ksu.edu.sa/tafseer/saadi/sura112-aya1.html"),
            ),
        ))
        add(Remembrance(
            id = "C314", quran = false,
            title = "كن سمحًا في البيع والشراء",
            deed = "عند الشراء ساوم بلطف، وإذا طالبت بدَينك فاطلبه بأدب. دعا النبي ﷺ بالرحمة لمن يتعامل بسماحة حين يبيع ويشتري ويطلب حقّه.",
            text = "رحم الله رجلًا سمحًا إذا باع وإذا اشترى وإذا اقتضى",
            reference = "صحيح البخاري 2076",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3716",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/UDtzwa60/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C315", quran = false,
            title = "استر زلّة أخيك",
            deed = "إن رأيت من صاحبك هفوة تخصّه، فانصحه سرًّا واحفظ كرامته. وإذا كان هناك من يتعرّض للأذى فأعِن على حمايته ورفع الضرر عنه.",
            text = "ومن ستر مسلمًا ستره الله في الدنيا والآخرة",
            reference = "صحيح مسلم 2699",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=19783",
            sourceNote = "المقصود ستر ما لا تستدعي معالجته إبلاغ من يرفع الضرر. حماية من يُعتدى عليه من النصيحة الواجبة.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/FrZgScE6/osoul"),
            ),
        ))
        add(Remembrance(
            id = "C316", quran = true,
            title = "قل الحق ولو على نفسك",
            deed = "إذا كنت سبب الخطأ، فقل ذلك ولو عاتبك الناس. الشهادة بالحقّ أمانة حتى حين تمسّك أو تمسّ قريبًا لك.",
            text = "",
            reference = "سورة النساء، الآية 134 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/4/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النساء 135", "https://quran.ksu.edu.sa/tafseer/saadi/sura4-aya135.html"),
            ),
        ))
        add(Remembrance(
            id = "C317", quran = true,
            title = "احذر الرشوة",
            deed = "إذا سبقك إنسان إلى حقّ أو دور، فلا تدفع مالًا لمن بيده القرار كي تتقدّم عليه. ما تقدر على دفعه لا يجعل حقّ غيرك لك.",
            text = "",
            reference = "سورة البقرة، الآية 187 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 188", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya188.html"),
            ),
        ))
        add(Remembrance(
            id = "C318", quran = false,
            title = "أكرم كبار السنّ",
            deed = "إذا مشيت مع كبير في السنّ، فامشِ على مَهله. وإذا حدّثك، فأصغِ إليه وأعطِه وقتَه حتى يُتمّ كلامه.",
            text = "إنّ من إجلال الله إكرامَ ذي الشَّيبة المسلم.",
            reference = "سنن أبي داود، 4843",
            attribution = "من قول رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/abudawud/4203",
            sourceNote = "ذو الشَّيبة هو المسلم الذي كبرت سنّه. وبيّن النبي ﷺ أن إكرامه من تعظيم الله.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/146706"),
            ),
        ))
        add(Remembrance(
            id = "C319", quran = true,
            title = "اترك ما تحبّ إذا أغضب الله",
            deed = "قد تنجذب إلى مال أو علاقة وأنت تعرف أن طريقها محرّم. تذكّر وقوفك بين يدي ربّك واستعن به على تركها.",
            text = "",
            reference = "سورة النازعات، الآية 39 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/79/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النازعات 40", "https://quran.ksu.edu.sa/tafseer/saadi/sura79-aya40.html"),
            ),
        ))
        add(Remembrance(
            id = "C320", quran = false,
            title = "نم على طهارة",
            deed = "من هدي النبي ﷺ أن تتوضّأ عند النوم وضوءك للصلاة، ثم تضطجع على جانبك الأيمن. اختم يومك بهذه السنّة.",
            text = "إذا أتيت مضجعك فتوضأ وضوءك للصلاة",
            reference = "صحيح البخاري 247",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/239",
        ))
        add(Remembrance(
            id = "C321", quran = true,
            title = "لا تقطع عونك بسبب خصومة",
            deed = "قد تكون ساعدت قريبًا محتاجًا ثم بلغك أنه أساء إليك. إن قدرت أن تستمرّ في إحسانك إليه طلبًا لمغفرة الله، فذلك من العفو.",
            text = "",
            reference = "سورة النور، الآية 22 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 22", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya22.html"),
            ),
        ))
        add(Remembrance(
            id = "C322", quran = true,
            title = "استبشر بسلام أهل الجنّة",
            deed = "يصف القرآن أهل التقوى يدخلون الجنّة جماعات، ويُستقبلون بالسلام. تذكّر هذا اللقاء حين يشقّ عليك الثبات على طاعة.",
            text = "",
            reference = "سورة الزمر، الآية 70 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/39/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الزمر 73", "https://quran.ksu.edu.sa/tafseer/saadi/sura39-aya73.html"),
            ),
        ))
        add(Remembrance(
            id = "C323", quran = true,
            title = "اشكر الله على نعمه",
            deed = "حين تستمتع بصحّة أو راحة أو لقمة طيبة، اذكر فضل الله عليك. اشكره بلسانك وأحسن استعمال نعمته.",
            text = "",
            reference = "سورة البقرة، الآية 151 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 152", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya152.html"),
            ),
        ))
        add(Remembrance(
            id = "C324", quran = true,
            title = "اطلب الصبر عند الشدّة",
            deed = "قد تواجه موقفًا تخشى أن تضعف فيه أو تقول ما تندم عليه. اسأل الله صبرًا يثبّتك، كما سأله المؤمنون مع طالوت.",
            text = "",
            reference = "سورة البقرة، الآية 248 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 250", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya250.html"),
            ),
        ))
        add(Remembrance(
            id = "C325", quran = true,
            title = "حافظ على نظافة المسجد",
            deed = "قد يبقى في موضع صلاتك منديل أو غلاف يسهل أن تحمله معك. اترك لمن يصلّي بعدك مكانًا نظيفًا كما تحبّ أن تجده.",
            text = "",
            reference = "سورة البقرة، الآية 124 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceNote = "ورد الأمر في البيت الحرام. والعناية بنظافة المصلّى مثال عملي من جنس العناية بموضع العبادة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 125", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya125.html"),
            ),
        ))
        add(Remembrance(
            id = "C326", quran = true,
            title = "نزّه الله عن الشبيه",
            deed = "حين تتأمّل أسماء الله وصفاته تذكّر أنه ليس كمثله شيء، وهو السميع البصير. عظّم ربّك كما عرّفك بنفسه.",
            text = "",
            reference = "سورة الشورى، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/42/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشورى 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura42-aya11.html"),
            ),
        ))
        add(Remembrance(
            id = "C327", quran = false,
            title = "اقترض وأنت تنوي الوفاء",
            deed = "قبل أن تأخذ مال أحد، اعزم بصدق على ردّه. ثم خذ بالأسباب التي تعينك على حفظ حقّه.",
            text = "من أخذ أموال الناس يريد أداءها أدى الله عنه",
            reference = "صحيح البخاري 2387",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2212",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/10981"),
            ),
        ))
        add(Remembrance(
            id = "C328", quran = false,
            title = "لا تؤذِ المصلّين برائحة كريهة",
            deed = "من أكل ثومًا أو بصلًا وبقيت رائحته فليتجنّب المسجد حتى تزول. راعِ من يقف إلى جوارك في الصلاة.",
            text = "فلا يقربن مسجدنا",
            reference = "صحيح مسلم 564",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=2&mainId=13042",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/3775"),
            ),
        ))
        add(Remembrance(
            id = "C329", quran = true,
            title = "لا تحمّل أحدًا ذنب غيره",
            deed = "إذا أخطأ شخص فلا تعاقب أخاه ولا تعيّر أبناءه بفعله. كل إنسان مسؤول عن عمله.",
            text = "",
            reference = "سورة الأنعام، الآية 166 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/6/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأنعام 164", "https://quran.ksu.edu.sa/tafseer/saadi/sura6-aya164.html"),
            ),
        ))
        add(Remembrance(
            id = "C330", quran = true,
            title = "اجتنب الربا",
            deed = "حرّم الله الربا. فإذا أقرضت أحدًا مئة دينار، فلا تشترط عليه أن يردّها مئة وعشرة.",
            text = "",
            reference = "سورة البقرة، الآية 274 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 275", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya275.html"),
            ),
        ))
        add(Remembrance(
            id = "C331", quran = true,
            title = "اترك المكان صالحًا لمن بعدك",
            deed = "إذا استعملت مرفقًا مشتركًا، فاتركه سليمًا لينتفع به من يأتي بعدك. من صور الإفساد أن تُتلف شيئًا يحتاج إليه جيرانك كما تحتاج إليه.",
            text = "",
            reference = "سورة الأعراف، الآية 55 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 56", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya56.html"),
            ),
        ))
        add(Remembrance(
            id = "C332", quran = true,
            title = "ابتعد عن الخطوة التي تجرّك إلى الحرام",
            deed = "قد يبدأ التشهير بشخص بسؤال يبدو عابرًا «أرأيتم ماذا فعل؟». إن عرفت إلى أين يذهب الحديث، فدعه من أوّله.",
            text = "",
            reference = "سورة النور، الآية 21 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النور 21", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya21.html"),
            ),
        ))
        add(Remembrance(
            id = "C333", quran = false,
            title = "استخِر الله فيما تُقبل عليه",
            deed = "إذا هممت بأمر مباح كالزواج أو العمل، فصلِّ ركعتين من غير الفريضة وادعُ بدعاء الاستخارة. اسأل الله أن ييسّر لك الخير.",
            text = "إذا هم أحدكم بالأمر فليركع ركعتين من غير الفريضة",
            reference = "صحيح البخاري 1166",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/1096",
            sourceNote = "حديث جابر يذكر الركعتين ودعاء الاستخارة. وفيه سؤال الله أن يقدّر الخير ويصرف الشرّ، من غير تعليق الجواب على رؤيا.",
        ))
        add(Remembrance(
            id = "C334", quran = true,
            title = "دع العتاب بعد العفو",
            deed = "حين عفا يوسف عن إخوته، رفع عنهم اللوم. إن سامحت قريبًا، فلا تُعِد عليه قصّة خطئه كلّما اختلفتما.",
            text = "",
            reference = "سورة يوسف، الآية 92 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/12/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يوسف 92", "https://quran.ksu.edu.sa/tafseer/saadi/sura12-aya92.html"),
            ),
        ))
        add(Remembrance(
            id = "C335", quran = true,
            title = "ارجُ لأهلك لقاء الجنّة",
            deed = "اسأل الله أن يجمعك بأهلك في الجنّة. ومن حبّك لهم أن تعينهم في الدنيا على الإيمان والعمل الصالح الذي ترجوه لنفسك.",
            text = "",
            reference = "سورة الطور، الآية 19 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/52/text",
            sourceNote = "قُيّدت البشارة في الآية باتّباع الذريّة آباءها بإيمان.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الطور 21", "https://quran.ksu.edu.sa/tafseer/saadi/sura52-aya21.html"),
            ),
        ))
        add(Remembrance(
            id = "C336", quran = true,
            title = "اشكر النعمة بالعمل",
            deed = "إن رزقك الله مهارة، فانفع بها غيرك. ومن شكر الصحّة والمال والوقت أن تستعمل ما عندك فيما يرضيه.",
            text = "",
            reference = "سورة سبأ، الآية 13 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/34/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الآية · سبأ 13", "https://surahquran.com/aya-tafsir-13-34.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC337() {
        add(Remembrance(
            id = "C337", quran = true,
            title = "توكّل على الله عند الخوف",
            deed = "حين خاف المؤمنون مع موسى، أعلنوا توكّلهم على الله. خذ بما تقدر عليه وفوّض عاقبة الأمر إليه.",
            text = "",
            reference = "سورة يونس، الآية 85 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/10/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · يونس 85", "https://quran.ksu.edu.sa/tafseer/saadi/sura10-aya85.html"),
            ),
        ))
        add(Remembrance(
            id = "C338", quran = true,
            title = "كُلْ واشرب باعتدال",
            deed = "ضع في طبقك من الطعام ما تحتاج، وزد إن احتجت. من شكر النعمة أن تستمتع بها وتبتعد عن الإسراف.",
            text = "",
            reference = "سورة الأعراف، الآية 29 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 31", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya31.html"),
            ),
        ))
        add(Remembrance(
            id = "C339", quran = true,
            title = "اجعل حياتك لله",
            deed = "انوِ رضا الله في عبادتك، وفيما تكسبه لأهلك، وفيما تقدّمه لغيرك. حين تعرف لمن تعمل، يهون عليك أن يمضي إحسانك من غير مديح.",
            text = "",
            reference = "سورة الأنعام، الآية 164 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/6/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الآية · الأنعام 162", "https://surahquran.com/aya-tafsir-162-6.html"),
            ),
        ))
        add(Remembrance(
            id = "C340", quran = false,
            title = "اعتزّ بالكسب الحلال",
            deed = "من العمل الشريف ما لا يلتفت الناس إليه مع أنهم يحتاجون إليه كلّ يوم. اعتزّ بالكسب الحلال الذي تعيل به نفسك وأهلك.",
            text = "ما أكل أحد طعامًا قط خيرًا من أن يأكل من عمل يده",
            reference = "صحيح البخاري 2072",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3752",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/11665"),
            ),
        ))
        add(Remembrance(
            id = "C341", quran = false,
            title = "لا تضرب من يعيش معك",
            deed = "وصفت عائشة خُلق النبي ﷺ مع النساء والخدم، فذكرت أنه لم يضرب امرأة ولا خادمًا. تعلّم منه أن تعالج الخلاف من غير إيذاء.",
            text = "ما ضرب رسول الله ﷺ شيئًا قط بيده ولا امرأة ولا خادمًا",
            reference = "صحيح مسلم 2328",
            attribution = "قالت عائشة رضي الله عنها",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/4296",
            sourceNote = "هذه شهادة عائشة رضي الله عنها على فعل النبي ﷺ، وهي من أهل بيته وأعلم الناس بمعاشرته.",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/h/vK6ZPkSg?osoul=1"),
            ),
        ))
        add(Remembrance(
            id = "C342", quran = true,
            title = "أحسن إلى من يخالفك في الدين",
            deed = "جارك أو زميلك الذي يسالمك يستحقّ البرّ والعدل. من ذلك أن تعينه في حاجته وتحفظ حقّه في المعاملة.",
            text = "",
            reference = "سورة الممتحنة، الآية 8 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/60/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الممتحنة 8", "https://quran.ksu.edu.sa/tafseer/saadi/sura60-aya8.html"),
            ),
        ))
        add(Remembrance(
            id = "C343", quran = true,
            title = "أوفِ بما تعاقدت عليه",
            deed = "عقد الإيجار أو العمل يرتّب حقوقًا للطرفين. اقرأ ما تلتزم به واحفظ الشروط المشروعة بعد موافقتك عليها.",
            text = "",
            reference = "سورة المائدة، الآيتان 1–2 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 1", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya1.html"),
            ),
        ))
        add(Remembrance(
            id = "C344", quran = false,
            title = "ازرع ما ينتفع به غيرك",
            deed = "ما يأكله إنسان أو طير أو دابّة من غرس المسلم صدقة له. قد يمتدّ نفع شجرة صغيرة لأطول مما تتوقّع.",
            text = "إلا كان له به صدقة",
            reference = "صحيح البخاري 2320",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2152",
        ))
        add(Remembrance(
            id = "C345", quran = true,
            title = "تذكّر الله قبل أن تسترسل في الخطأ",
            deed = "قد تهمّ بإرسال كلمة تنتقم بها لنفسك. إذا ذكّرك الله بحرمة الظلم، فأمسك عنها وأنت قادر على إرسالها.",
            text = "",
            reference = "سورة الأعراف، الآية 201 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/7/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 201", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya201.html"),
            ),
        ))
        add(Remembrance(
            id = "C346", quran = false,
            title = "لا تستعجل إجابة الدعاء",
            deed = "قد تدعو طويلًا ولا ترى ما تمنّيت. واصل الدعاء بحسن ظنّ بالله، واحذر أن تتركه لأن الإجابة تأخّرت في نظرك.",
            text = "يستجاب لأحدكم ما لم يعجل",
            reference = "صحيح البخاري 6340",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/5865",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/10630"),
            ),
        ))
        add(Remembrance(
            id = "C347", quran = false,
            title = "لا تُخِف أحدًا ولو مازحًا",
            deed = "قد تُخفي هاتف صاحبك لتضحك حين يبحث عنه، وهو يخاف أن يكون قد ضاع. اختر مزاحًا يضحك فيه معك ويشعر معك بالأمان.",
            text = "لا يحلّ لمسلم أن يروّع مسلمًا.",
            reference = "سنن أبي داود، 5004",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/abudawud/4351",
            sourceNote = "صحّحه الألباني. جاء الحديث بعدما أخذ بعض الصحابة حبلًا كان مع رجل نائم ففزع. ويدخل في النهي أن تُخيف إنسانًا بقصد المزاح.",
            sourceLinks = listOf(
                DhikrSourceLink("شرح الحديث · الدرر السنيّة", "https://dorar.net/hadith/sharh/29110"),
            ),
        ))
        add(Remembrance(
            id = "C348", quran = true,
            title = "استبشر بما أعدّ الله لأهل الطاعة",
            deed = "ربما قمت تصلّي في ليل هادئ لا يشعر بك فيه أحد. يعلم الله عملك، وقد أخفى لأهل الطاعة فرحًا يفوق ما يعرفونه في الدنيا.",
            text = "",
            reference = "سورة السجدة، الآية 17 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/32/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · السجدة 17", "https://quran.ksu.edu.sa/tafseer/saadi/sura32-aya17.html"),
            ),
        ))
        add(Remembrance(
            id = "C349", quran = true,
            title = "انتبه إلى النعم التي ألِفتها",
            deed = "من النعم أن تتنفّس بيسر، وأن تجد ماءً حين تعطش، ومن يسأل عنك إذا غبت. تذكّر فضل الله في الأشياء التي اعتدتها.",
            text = "",
            reference = "سورة النحل، الآية 18 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/16/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الآية · النحل 18", "https://surahquran.com/aya-tafsir-18-16.html"),
            ),
        ))
        add(Remembrance(
            id = "C350", quran = true,
            title = "أحِبّ أخاك وأختك في الإسلام",
            deed = "من محبّتك لإخوتك في الإسلام أن تفرح لفرحهم وتهتمّ بما يؤلمهم. هنّئ من جاءه خبر يسعده، وكن قريبًا ممّن يمرّ بوقت صعب.",
            text = "",
            reference = "سورة الحجرات، الآية 10 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/49/text",
            sourceNote = "يبيّن السعدي أن الإيمان يجمع المؤمنين أينما كانوا، وأن من حقّ هذه الأخوّة أن يحبّ المسلم لأخيه ما يحبّ لنفسه.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الحجرات 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura49-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C351", quran = true,
            title = "تحرَّ الحلال في طعامك",
            deed = "اختر لنفسك وأهلك من الطعام ما أباحه الله وكان طيّبًا. وما أشكل عليك حكمه فاسأل عنه من يعلم.",
            text = "",
            reference = "سورة البقرة، الآية 167 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/2/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · البقرة 168", "https://quran.ksu.edu.sa/tafseer/saadi/sura2-aya168.html"),
            ),
        ))
        add(Remembrance(
            id = "C352", quran = true,
            title = "تعاون على الخير",
            deed = "قد تعرف من يحتاج إلى مساعدة، ويعرف صاحبك كيف يقضي حاجته. اجمع بينهما بإذن صاحب الحاجة، فيكون لكلٍّ منكما نصيب في الخير.",
            text = "",
            reference = "سورة المائدة، الآية 3 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 2", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya2.html"),
            ),
        ))
        add(Remembrance(
            id = "C353", quran = false,
            title = "ارضَ بما يكفيك",
            deed = "كلّما رأيت شيئًا يعجبك عند غيرك، تذكّر ما يكفيك أنت وأهلك. من غنى النفس أن تجد الكفاية في رزقك وتهنأ به.",
            text = "ولكن الغنى غنى النفس",
            reference = "صحيح البخاري 6446",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/3852",
            sourceLinks = listOf(
                DhikrSourceLink("رواية الحديث وموضعه", "https://dorar.net/hadith/sharh/9005"),
            ),
        ))
        add(Remembrance(
            id = "C354", quran = true,
            title = "فوّض أمرك إلى الله",
            deed = "قد تبذل جهدك في أمر وتبقى نتيجته خارج قدرتك. فوّضه إلى الله كما فعل المؤمن من آل فرعون، وامضِ فيما تقدر عليه.",
            text = "",
            reference = "سورة غافر، الآية 44 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/40/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · غافر 44", "https://quran.ksu.edu.sa/tafseer/saadi/sura40-aya44.html"),
            ),
        ))
        add(Remembrance(
            id = "C355", quran = true,
            title = "شاور من معك",
            deed = "القرار الذي يمسّ أهل بيتك أو فريقك يستحقّ أن تسمع آراءهم. وبعد أن تعزم، توكّل على الله وامضِ.",
            text = "",
            reference = "سورة آل عمران، الآية 159 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 159", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya159.html"),
            ),
        ))
        add(Remembrance(
            id = "C356", quran = true,
            title = "اطلب رزقك وقلبك مع الله",
            deed = "يأذن الله بالسعي في الرزق بعد صلاة الجمعة ويذكّر بفضله. عُد إلى عملك وأنت ترجو رزقه وتحفظ حقّه في كسبك.",
            text = "",
            reference = "سورة الجمعة، الآية 10 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/62/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الجمعة 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura62-aya10.html"),
            ),
        ))
        add(Remembrance(
            id = "C357", quran = false,
            title = "أعطِ الطريق حقّه",
            deed = "إذا جلست مع أصحابك في مكان يمرّ منه الناس، فلا تضيّقوا عليهم، وردّوا سلامهم، وكفّوا ما يؤذيهم.",
            text = "غض البصر وكف الأذى ورد السلام",
            reference = "صحيح البخاري 2465",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2285",
        ))
        add(Remembrance(
            id = "C358", quran = true,
            title = "هذّب خُلقًا تعرفه في نفسك",
            deed = "إن كنت تقاطع الناس، فدرّب نفسك على أن تسمع الجملة إلى آخرها. إصلاح خُلق تعرفه في نفسك يبدأ بمثل هذا الفعل حين يتكرّر.",
            text = "",
            reference = "سورة الشمس، الآية 9 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/91/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الشمس 9", "https://quran.ksu.edu.sa/tafseer/saadi/sura91-aya9.html"),
            ),
        ))
        add(Remembrance(
            id = "C359", quran = false,
            title = "أعطِ بدنك حقّه",
            deed = "حين يطغى السهر أو العمل على راحتك، تذكّر حقّ بدنك وحقّ أهلك. أعطِ العبادة والنوم والأسرة نصيبها من وقتك.",
            text = "فأعط كل ذي حق حقه",
            reference = "صحيح البخاري 1968",
            attribution = "من كلام سلمان رضي الله عنه، وأقرّه النبي ﷺ",
            sourceUrl = "https://hadeethenc.com/ar/browse/hadith/5801",
            sourceNote = "هذه وصية سلمان لأبي الدرداء، وقد أقرّها النبي ﷺ بقوله «صدق سلمان».",
        ))
        add(Remembrance(
            id = "C360", quran = true,
            title = "صاحب من يعينك على طاعة الله",
            deed = "إذا وجدت من يصحبك إلى الصلاة ويذكّرك بالله، فاحفظ صحبته. لا تنصرف عنه طمعًا في قرب شخص أكثر مالًا أو نفوذًا.",
            text = "",
            reference = "سورة الكهف، الآية 28 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/18/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 28", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya28.html"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC361() {
        add(Remembrance(
            id = "C361", quran = true,
            title = "تذكّر حرص النبي ﷺ عليك",
            deed = "وصف الله نبيّه ﷺ بأنه يعزّ عليه ما يشقّ على أمّته. حين تتعلّم أمرًا من سنّته، تذكّر حرصه على هدايتك ورحمته بالمؤمنين.",
            text = "",
            reference = "سورة التوبة، الآية 129 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · التوبة 128", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya128.html"),
            ),
        ))
        add(Remembrance(
            id = "C362", quran = true,
            title = "اذكر النعمة بتواضع",
            deed = "إذا تحدّثت عن خير أصابك، فانسب الفضل إلى الله. ليكن حديثك شكرًا له، واحفظ مشاعر من حُرم تلك النعمة.",
            text = "",
            reference = "سورة الضحى، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/93/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الضحى 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura93-aya11.html"),
            ),
        ))
        add(Remembrance(
            id = "C363", quran = true,
            title = "استعن بالله على الوسوسة",
            deed = "قد تُلحّ عليك فكرة تدعوك إلى الشرّ. في سورة الناس يعلّمك الله أن تلجأ إليه ليحميك من شرّ الوسواس.",
            text = "",
            reference = "سورة الناس، الآية 4 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/114/text",
            sourceNote = "يُفهم هذا المقتطف مع مطلع سورة الناس، حيث يسأل القارئ ربّه الحماية من شرّ الوسواس.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الناس 4", "https://quran.ksu.edu.sa/tafseer/saadi/sura114-aya4.html"),
            ),
        ))
        add(Remembrance(
            id = "C364", quran = true,
            title = "اجتمعوا على دين الله",
            deed = "جمعنا الله بالإسلام وجعلنا إخوة. إذا اختلفت مع أخيك في رأي، فاحفظ الودّ بينكما، ولا تطلب من أصحابكما أن يختاروا بينكما.",
            text = "",
            reference = "سورة آل عمران، الآية 103 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceNote = "يشرح الطبري أن الله يأمر المؤمنين بالتمسّك بدينه والاجتماع على الحقّ. ويذكّر السعدي بما تصفه بقيّة الآية من نعمة الله حين جمع بالإسلام قلوبًا كانت بينها عداوة.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الطبري · آل عمران 103", "https://quran.ksu.edu.sa/tafseer/tabary/sura3-aya103.html"),
                DhikrSourceLink("تفسير السعدي · آل عمران 103", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya103.html"),
            ),
        ))
        add(Remembrance(
            id = "C365", quran = true,
            title = "لا تُعِن على ظلم أحد",
            deed = "إذا حاول صديق أن يضمّ اسمك إلى شكوى تعلم أنها كاذبة، فارفض واشرح له ما فيها من ظلم. من حقّ الصداقة أن تنصحه حين يخطئ.",
            text = "",
            reference = "سورة المائدة، الآية 3 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · المائدة 2", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya2.html"),
            ),
        ))
        add(Remembrance(
            id = "C366", quran = true,
            title = "لا تَلُم من بذل ما يستطيع",
            deed = "قد يتطوّع أخوك لمساعدتك، ثم يعجز عن إتمام ما كنت ترجوه. اشكره على ما فعله، واعذره فيما كان فوق قدرته.",
            text = "",
            reference = "سورة التوبة، الآية 92 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceNote = "موضع الفكرة في «قواعد قرآنية»، القاعدة 7، ص 47.",
            sourceLinks = listOf(
                DhikrSourceLink("قواعد قرآنية · القاعدة 7، ص 47", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf#page=47"),
                DhikrSourceLink("تفسير السعدي · التوبة 91", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya91.html"),
            ),
        ))
        add(Remembrance(
            id = "C367", quran = true,
            title = "كثرة الحرام لا تجعله حلالًا",
            deed = "قد ترى الغشّ منتشرًا حتى يبدو لك أمرًا عاديًّا. تمسّك بأمانتك، ولو رأيت من يغشّ يكسب أكثر منك.",
            text = "",
            reference = "سورة المائدة، الآية 102 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/5/text",
            sourceNote = "موضع الفكرة في «قواعد قرآنية»، القاعدة 16، ص 103.",
            sourceLinks = listOf(
                DhikrSourceLink("قواعد قرآنية · القاعدة 16، ص 103", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf#page=103"),
                DhikrSourceLink("تفسير السعدي · المائدة 100", "https://quran.ksu.edu.sa/tafseer/saadi/sura5-aya100.html"),
            ),
        ))
        add(Remembrance(
            id = "C368", quran = false,
            title = "لا تُغضب الله لتُرضي الناس",
            deed = "قد يطلب منك صديق أن تكذب من أجله. اعتذر منه بلطف وقل الصدق، ولو غضب منك.",
            text = "من التمس رضا الله بسخط الناس كفاه الله مؤنة الناس",
            reference = "جامع الترمذي، 2414 · صحّحه الألباني",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://dorar.net/hadith/sharh/35889",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «الإطراق الأخير».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · الإطراق الأخير", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D8%A7%D9%84%D8%A5%D8%B7%D8%B1%D8%A7%D9%82-%D8%A7%D9%84%D8%A3%D8%AE%D9%8A%D8%B1/"),
            ),
        ))
        add(Remembrance(
            id = "C369", quran = true,
            title = "داوِ قسوة قلبك بالقرآن",
            deed = "قد تسمع آية كانت تؤثّر فيك، ثم تمرّ بك اليوم وأنت مشغول عنها. ارجع إليها واقرأها على مهل، وفكّر فيما يقوله الله لك فيها.",
            text = "",
            reference = "سورة الحديد، الآية 15 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/57/text",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «فضل الصخور على القلوب».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · فضل الصخور على القلوب", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D9%81%D8%B6%D9%84-%D8%A7%D9%84%D8%B5%D8%AE%D9%88%D8%B1-%D8%B9%D9%84%D9%89-%D8%A7%D9%84%D9%82%D9%84%D9%88%D8%A8/"),
                DhikrSourceLink("تفسير السعدي · الحديد 16", "https://quran.ksu.edu.sa/tafseer/saadi/sura57-aya16.html"),
            ),
        ))
        add(Remembrance(
            id = "C370", quran = false,
            title = "انصح برفق ودَع لصاحبك أن يختار",
            deed = "إذا استشارك صديق في قرار يخصّه، فقل له ما تراه خيرًا وبيّن له السبب. وإن اختار غير رأيك، فلا تجعل ذلك سببًا للجفاء بينكما.",
            text = "ولا تنصح على شرط القبول منك",
            reference = "الأخلاق والسير · ابن حزم",
            attribution = "من كلام ابن حزم",
            sourceUrl = "https://books.islamway.net/1/4663/15_IbnHazm_AkhlaqMdwatNfoos.pdf#page=60",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 401.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 401", "https://shamela.ws/book/121380/401"),
            ),
        ))
        add(Remembrance(
            id = "C371", quran = false,
            title = "واسِ من فقد عزيزًا",
            deed = "إذا فقد صديقك عزيزًا، فاتصل به ولو لم تعرف ماذا تقول. اسأل عنه بعد أن ينصرف المعزّون أيضًا، واسمع له إن أحبّ أن يتكلّم.",
            text = "اللهم اغفر لأبي سلمة وارفع درجته في المهديين",
            reference = "صحيح مسلم، 920",
            attribution = "من دعاء النبي ﷺ لأبي سلمة بعد وفاته",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/muslim/1528",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 408.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 408", "https://shamela.ws/book/121380/408"),
            ),
        ))
        add(Remembrance(
            id = "C372", quran = false,
            title = "لا تُشوِّش على من يصلّي",
            deed = "إذا قرأت القرآن وبقربك من يصلّي، فاخفض صوتك. من يصلّي بجوارك يناجي ربّه أيضًا.",
            text = "فلا يؤذينّ بعضكم بعضًا، ولا يرفع بعضكم على بعض في القراءة",
            reference = "سنن أبي داود، 1332",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://dorar.net/h/ay6QwgM7/osoul",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 215.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 215", "https://shamela.ws/book/121380/215"),
            ),
        ))
        add(Remembrance(
            id = "C373", quran = false,
            title = "اختر باب الخير الذي تُحسنه",
            deed = "قد يُحسن صاحبك تعليم القرآن، وتُحسن أنت رعاية مريض. بعد أداء الفرائض، لكلٍّ منكما بابٌ يتقرّب به إلى الله.",
            text = "إنّ الله قسم الأعمال كما قسم الأرزاق",
            reference = "سير أعلام النبلاء · ترجمة الإمام مالك",
            attribution = "من كلام الإمام مالك",
            sourceUrl = "https://www.islamland.com/uploads/books/ar_08_sir_a3lam_elnobalaa.pdf#page=114",
            sourceNote = "موضع الفكرة في «قواعد قرآنية»، القاعدة 48، ص 295.",
            sourceLinks = listOf(
                DhikrSourceLink("قواعد قرآنية · القاعدة 48، ص 295", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf#page=295"),
            ),
        ))
        add(Remembrance(
            id = "C374", quran = false,
            title = "أصلح بين الناس من غير ضغط",
            deed = "قد يطلب منك صديق أن تتوسّط ليعود إلى زوجته السابقة. انقل رغبته بأدب، واحترم جوابها إن اختارت ألّا تعود.",
            text = "إنما أنا أشفع",
            reference = "صحيح البخاري، 5283",
            attribution = "من جواب النبي ﷺ لبريرة حين سألته إن كان يأمرها بالرجوع إلى زوجها",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/4875",
            sourceNote = "موضع الفكرة في «قواعد قرآنية»، القاعدة 6، ص 41.",
            sourceLinks = listOf(
                DhikrSourceLink("قواعد قرآنية · القاعدة 6، ص 41", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf#page=41"),
            ),
        ))
        add(Remembrance(
            id = "C375", quran = true,
            title = "لا تلجأ إلى السحرة",
            deed = "إذا اشتدّ بك همّ، فقد يعرض عليك أحد أن يزيله بسحر. أعرض عنه، واسأل الله العون وخذ بالأسباب المشروعة.",
            text = "",
            reference = "سورة طه، الآية 68 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/20/text",
            sourceNote = "موضع الفكرة في «قواعد قرآنية»، القاعدة 11، ص 73.",
            sourceLinks = listOf(
                DhikrSourceLink("قواعد قرآنية · القاعدة 11، ص 73", "https://www.islamland.com/uploads/books/ar_kawaed_qurania.pdf#page=73"),
                DhikrSourceLink("تفسير السعدي · طه 69", "https://quran.ksu.edu.sa/tafseer/saadi/sura20-aya69.html"),
            ),
        ))
        add(Remembrance(
            id = "C376", quran = false,
            title = "اطمئنّ في ركوعك وسجودك",
            deed = "إذا ركعت، فدع جسدك يستقرّ قبل أن ترفع رأسك. وافعل ذلك في سجودك وجلوسك بين السجدتين. هكذا علّم النبي ﷺ الرجل الذي استعجل في صلاته.",
            text = "ثم اركع حتى تطمئن راكعًا",
            reference = "صحيح البخاري، 757",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/715",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «السجود بين السهام».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · السجود بين السهام", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D8%A7%D9%84%D8%B3%D8%AC%D9%88%D8%AF-%D8%A8%D9%8A%D9%86-%D8%A7%D9%84%D8%B3%D9%87%D8%A7%D9%85/"),
            ),
        ))
        add(Remembrance(
            id = "C377", quran = false,
            title = "خَف من النفاق على نفسك",
            deed = "كان أصحاب النبي ﷺ يخافون النفاق على أنفسهم. ومن صدقك مع الله أن تراجع وعدًا أخلفته أو كذبة قلتها وتُصلح ما فعلت.",
            text = "أدركت ثلاثين من أصحاب النبي ﷺ، كلّهم يخاف النفاق على نفسه",
            reference = "أثر علّقه البخاري في كتاب الإيمان",
            attribution = "من كلام عبد الله بن أبي مليكة",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?bookId=1&mainId=91",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «هل مجتمعنا خير من مجتمع رسول الله ﷺ؟».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · هل مجتمعنا خير من مجتمع رسول الله ﷺ؟", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D9%87%D9%84-%D9%85%D8%AC%D8%AA%D9%85%D8%B9%D9%86%D8%A7-%D8%AE%D9%8A%D8%B1-%D9%85%D9%86-%D9%85%D8%AC%D8%AA%D9%85%D8%B9-%D8%B1%D8%B3%D9%88%D9%84-%D8%A7%D9%84%D9%84%D9%87-%EF%B7%BA/"),
            ),
        ))
        add(Remembrance(
            id = "C378", quran = true,
            title = "أوفِ بما عاهدت الله عليه",
            deed = "قد يعاهد إنسان ربّه أن يتصدّق إن وسّع عليه. فإذا جاءه المال شقّ عليه أن يعطي منه. تذكّر عهدك حين يصير الوفاء به ممكنًا.",
            text = "",
            reference = "سورة التوبة، الآية 76 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «هل مجتمعنا خير من مجتمع رسول الله ﷺ؟».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · هل مجتمعنا خير من مجتمع رسول الله ﷺ؟", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D9%87%D9%84-%D9%85%D8%AC%D8%AA%D9%85%D8%B9%D9%86%D8%A7-%D8%AE%D9%8A%D8%B1-%D9%85%D9%86-%D9%85%D8%AC%D8%AA%D9%85%D8%B9-%D8%B1%D8%B3%D9%88%D9%84-%D8%A7%D9%84%D9%84%D9%87-%EF%B7%BA/"),
                DhikrSourceLink("تفسير السعدي · التوبة 75", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya75.html"),
            ),
        ))
        add(Remembrance(
            id = "C379", quran = true,
            title = "لا تجعل الدين مادّة للمزاح",
            deed = "إذا كان الكلام يسخر من آية أو من رسول الله ﷺ، فلا تقله ولا تنشره لتُضحك غيرك. عذر المزاح لا يهوّن الاستهزاء بالدين.",
            text = "",
            reference = "سورة التوبة، الآية 65 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/9/text",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «هل مجتمعنا خير من مجتمع رسول الله ﷺ؟».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · هل مجتمعنا خير من مجتمع رسول الله ﷺ؟", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D9%87%D9%84-%D9%85%D8%AC%D8%AA%D9%85%D8%B9%D9%86%D8%A7-%D8%AE%D9%8A%D8%B1-%D9%85%D9%86-%D9%85%D8%AC%D8%AA%D9%85%D8%B9-%D8%B1%D8%B3%D9%88%D9%84-%D8%A7%D9%84%D9%84%D9%87-%EF%B7%BA/"),
                DhikrSourceLink("تفسير السعدي · التوبة 65", "https://quran.ksu.edu.sa/tafseer/saadi/sura9-aya65.html"),
            ),
        ))
        add(Remembrance(
            id = "C380", quran = false,
            title = "لا تفجع طائرًا بصغاره",
            deed = "إذا وجد طفلك عشًّا فيه فراخ، فدعه يراها من بعيد. أخذ أصحاب النبي ﷺ فرخين، فلمّا رأى قلق أمّهما أمرهم أن يردّوهما إليها.",
            text = "من فجع هذه بولدها؟ ردّوا ولدها إليها",
            reference = "سنن أبي داود، 2675",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/abudawud/2300",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «لحظة فداء».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · لحظة فداء", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D9%84%D8%AD%D8%B8%D8%A9-%D9%81%D8%AF%D8%A7%D8%A1/"),
            ),
        ))
        add(Remembrance(
            id = "C381", quran = false,
            title = "تأكّد قبل أن تقول «قال رسول الله»",
            deed = "قد تصلك عبارة جميلة ينسبها أحد إلى النبي ﷺ. ابحث عنها في مصدر موثوق، وإن لم تعرف صحّتها فلا تنشرها على أنها حديث.",
            text = "من كذب عليّ متعمّدًا فليتبوّأ مقعده من النار",
            reference = "صحيح البخاري، 110",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://dorar.net/h/p5jvqwIh/osoul",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 282.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 282", "https://shamela.ws/book/121380/282"),
            ),
        ))
        add(Remembrance(
            id = "C382", quran = false,
            title = "لا تقبل هديّة بسبب منصبك",
            deed = "إذا كنت تفصل في طلبات الناس وعرض عليك صاحب طلب هديّة لنفسك، فاسأل نفسك هل كان سيهديك لو لم يكن طلبه عندك؟ ارفض ما جاءك بسبب سلطتك على حقّه.",
            text = "فهلا جلس في بيت أبيه أو بيت أمّه فينظر أيُهدى له أم لا",
            reference = "صحيح البخاري، 2597",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2407",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 417.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 417", "https://shamela.ws/book/121380/417"),
            ),
        ))
        add(Remembrance(
            id = "C383", quran = false,
            title = "أطعِم من أعدّ لك الطعام",
            deed = "من طبخ لك الطعام تحمّل حرّه وتعبه. ادعُه ليأكل معك، أو أعطه نصيبًا ممّا أعدّه.",
            text = "إذا أتى أحدكم خادمه بطعامه، فإن لم يُجلسه معه فليناوله لقمة أو لقمتين",
            reference = "صحيح البخاري، 2557",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://diwanalsunnah.com/ar/hadith/bukhari/2370",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 451.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 451", "https://shamela.ws/book/121380/451"),
            ),
        ))
        add(Remembrance(
            id = "C384", quran = false,
            title = "اقتصِد في ماء الوضوء",
            deed = "افتح الصنبور بقدر ما تحتاج إليه لغسل أعضائك. كان النبي ﷺ يُتمّ وضوءه بمقدار قليل من الماء.",
            text = "ويتوضّأ بالمُدّ",
            reference = "صحيح البخاري، 201",
            attribution = "من وصف أنس بن مالك لوضوء النبي ﷺ",
            sourceUrl = "https://dorar.net/h/Wfgfc3QB/osoul",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 518.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 518", "https://shamela.ws/book/121380/517"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC385() {
        add(Remembrance(
            id = "C385", quran = false,
            title = "تجنّب في نفسك ما تكرهه من غيرك",
            deed = "إذا أزعجك أن يسخر أحد من خطئك أمام الناس، فتذكّر هذا الشعور حين يخطئ غيرك أمامك. تستطيع أن تصحّح له وتحفظ كرامته.",
            text = "فكلّ ما كرهه ونفر عنه من قول، أو فعل، أو خلق، فليتجنّبه",
            reference = "موسوعة الأخلاق · ص 79",
            attribution = "من كلام خالد الخرّاز",
            sourceUrl = "https://shamela.ws/book/121380/79",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 79.",
        ))
        add(Remembrance(
            id = "C386", quran = false,
            title = "تعلّم من خُلق معلّمك",
            deed = "حين يعيد المعلّم شرح مسألة للسائل من غير أن يُحرجه، تعلّم منه هذا الصبر أيضًا. ستحتاج إليه يوم يسألك غيرك.",
            text = "وخذ من أدبهم وأخلاقهم وهديهم",
            reference = "موسوعة الأخلاق · ص 82",
            attribution = "من كلام إبراهيم بن حبيب بن الشهيد لابنه",
            sourceUrl = "https://shamela.ws/book/121380/82",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 82.",
        ))
        add(Remembrance(
            id = "C387", quran = false,
            title = "يسّر الصلاة لمن يعمل معك",
            deed = "إذا كنت تنظّم العمل، فرتّب مواعيد الفريق بحيث يستطيع الناس أن يصلّوا في الوقت. قد يكفي أن يتناوبوا على خدمة الزبائن.",
            text = "الرئيس العاقل هو الذي يمكن العاملين معه من أداء ما افترض الله عليهم",
            reference = "موسوعة الأخلاق · ص 433",
            attribution = "من كلام خالد الخرّاز",
            sourceUrl = "https://shamela.ws/book/121380/433",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 433.",
        ))
        add(Remembrance(
            id = "C388", quran = true,
            title = "اتّبع النبي ﷺ في حياتك",
            deed = "من محبّتك لله أن تتعلّم كيف عاش رسوله ﷺ وتتّبع هديه. فإذا تعلّمت كيف كان يعامل أهله، فليَرَ أهلُك شيئًا من ذلك في معاملتك.",
            text = "",
            reference = "سورة آل عمران، الآية 31 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/3/text",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 287.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 287", "https://shamela.ws/book/121380/287"),
                DhikrSourceLink("تفسير السعدي · آل عمران 31", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya31.html"),
            ),
        ))
        add(Remembrance(
            id = "C389", quran = false,
            title = "أحسن إلى أهل صاحبك",
            deed = "إذا مرض صديقك وانشغل أهله برعايته، فاسألهم عمّا يحتاجون إليه. قد تعينهم بوجبة أو بقضاء حاجة تعذّر عليهم الخروج لها.",
            text = "ومن أدب الخلة توقير أهل الأصحاب، وعونهم قدر الإمكان",
            reference = "موسوعة الأخلاق · ص 408",
            attribution = "من كلام خالد الخرّاز",
            sourceUrl = "https://shamela.ws/book/121380/408",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 408.",
        ))
        add(Remembrance(
            id = "C390", quran = false,
            title = "لا تجعل السهر يُفوّتك الفجر",
            deed = "إذا تكرّر أن تسهر مع هاتفك ثم يفوتك الفجر، فغيّر وقت نومك وضع الهاتف بعيدًا عن فراشك. المحافظة على الصلاة تبدأ أحيانًا من الليلة السابقة.",
            text = "الصلاة على وقتها",
            reference = "صحيح البخاري، 527",
            attribution = "من جواب النبي ﷺ عن أحبّ العمل إلى الله",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?MainID=901",
            sourceNote = "موضع الفكرة في «رقائق القرآن»، فصل «السهر المجهول».",
            sourceLinks = listOf(
                DhikrSourceLink("رقائق القرآن · السهر المجهول", "https://iosakran.com/kutub/%D8%B1%D9%82%D8%A7%D8%A6%D9%82-%D8%A7%D9%84%D9%82%D8%B1%D8%A2%D9%86/%D8%A7%D9%84%D8%B3%D9%87%D8%B1-%D8%A7%D9%84%D9%85%D8%AC%D9%87%D9%88%D9%84/"),
            ),
        ))
        add(Remembrance(
            id = "C391", quran = false,
            title = "لا تستغلّ من يعمل عندك",
            deed = "إذا كنت مسؤولًا عن موظّف، فلا تطلب منه أن يقضي مشاويرك الخاصة وأنت تعرف أنه يستحي أن يرفض. احترم وقته والعمل الذي اتفقتما عليه.",
            text = "ولا يستغل الموظفين لخدمته الشخصية",
            reference = "موسوعة الأخلاق · ص 416",
            attribution = "من كلام خالد الخرّاز",
            sourceUrl = "https://shamela.ws/book/121380/416",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 416.",
        ))
        add(Remembrance(
            id = "C392", quran = true,
            title = "اقبل اعتذار صاحبك",
            deed = "قد يجرحك صاحبك بكلمة، ثم يعود ليقول إنه أخطأ. اسمعه، وإذا عفوت عنه فلا تُحرجه بإعادة كلمته أمام الناس.",
            text = "",
            reference = "سورة النور، الآية 22 · رواية قالون",
            attribution = "من قوله تعالى",
            sourceUrl = "https://quranpedia.net/surah/7/24/text",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 399.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 399", "https://shamela.ws/book/121380/399"),
                DhikrSourceLink("تفسير السعدي · النور 22", "https://quran.ksu.edu.sa/tafseer/saadi/sura24-aya22.html"),
            ),
        ))
        add(Remembrance(
            id = "C393", quran = false,
            title = "احفظ للعالِم فضله إذا أخطأ",
            deed = "إذا تبيّن لك خطأ قولٍ لعالِم تحبّه، فخذ بالصواب. ويمكنك أن تترك ذلك القول وتظلّ تذكر ما تعلّمته منه بخير.",
            text = "عدم متابعة العالم على زلته لا يعني عدم توقيره",
            reference = "موسوعة الأخلاق · ص 340",
            attribution = "من كلام خالد الخرّاز",
            sourceUrl = "https://shamela.ws/book/121380/340",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 340.",
        ))
        add(Remembrance(
            id = "C394", quran = false,
            title = "احفظ لسانك عن سبّ الصحابة",
            deed = "لأصحاب النبي ﷺ فضل صحبتهم له ونصرتهم لدينه. فإذا سمعت حديثًا عن خلاف وقع بينهم، فاحفظ لسانك عن الإساءة إليهم.",
            text = "لا تسبّوا أصحابي",
            reference = "صحيح مسلم، 2540",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://dorar.net/h/Z8pVPr1b",
            sourceNote = "موضع الفكرة في «موسوعة الأخلاق»، ص 275.",
            sourceLinks = listOf(
                DhikrSourceLink("موسوعة الأخلاق · ص 275", "https://shamela.ws/book/121380/275"),
            ),
        ))
        add(Remembrance(
            id = "C395", quran = false,
            title = "افرح بالثناء الذي لم تطلبه",
            deed = "ساعدتَ أسرةً لوجه الله ثم بلغك أن الناس يذكرون صنيعك بخير. افرح بهذه البشرى، وامضِ على النيّة التي بدأت بها.",
            text = "تلك عاجل بشرى المؤمن",
            reference = "رياض الصالحين، 1621 · صحيح مسلم، 2642",
            attribution = "من جواب النبي ﷺ لأبي ذرّ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/293",
            sourceNote = "سأل أبو ذرّ عن الثناء الذي يأتي بعد العمل. وفي توقيت الثناء فرق عن طلبه عند ابتداء العمل.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 2642", "https://sunnah.com/muslim:2642a"),
            ),
        ))
        add(Remembrance(
            id = "C396", quran = false,
            title = "استأذن قبل أن تُحضر ضيفًا معك",
            deed = "دعاك صديق إلى الغداء وأراد أخوك أن يرافقك. اسأل صاحب البيت على انفراد، واترك له أن يعتذر بارتياح.",
            text = "فإن شئت أن تأذن له، وإن شئت رجع",
            reference = "رياض الصالحين، 739 · صحيح البخاري، 2081",
            attribution = "من قول النبي ﷺ لصاحب الطعام",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/107",
            sourceNote = "في الخبر تبع رجلٌ المدعوّين فاستأذن له النبي ﷺ عند الباب. والسؤال قبل الوصول تطبيق للأدب نفسه.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2081", "https://sunnah.com/bukhari:2081"),
            ),
        ))
        add(Remembrance(
            id = "C397", quran = false,
            title = "لا تزايد وأنت لا تريد الشراء",
            deed = "طلب منك صديق أن ترفع السعر في مزاده حتى يدفع مشترٍ آخر أكثر. اعتذر، ولا تقدّم عرضًا إلا وأنت تريد الشراء به.",
            text = "نهى عن النجش",
            reference = "رياض الصالحين، 1581 · صحيح البخاري، 2142",
            attribution = "من حديث ابن عمر في نهي النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/280",
            sourceNote = "النجش أن يزيد في الثمن من لا يقصد الشراء ليغرّ غيره. ويقع ذلك في المزاد الإلكتروني كما يقع في السوق.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2142", "https://sunnah.com/bukhari:2142"),
            ),
        ))
        add(Remembrance(
            id = "C398", quran = false,
            title = "تفقّد من غاب ممّن يخدمون الناس",
            deed = "اعتدتَ رؤية رجل يفتح المسجد وينظّفه، ثم مرّت أيام ولم تره. اسأل عنه باسمه، فقد يكون مريضًا ويُسعده أن تتفقّده.",
            text = "ففقدها رسول الله صلى الله عليه وسلم، فسأل عنها أو عنه",
            reference = "رياض الصالحين، 256 · صحيح مسلم، 956",
            attribution = "من خبر أبي هريرة عن النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/36",
            sourceNote = "سأل النبي ﷺ عمّن كان يقمّ المسجد حين افتقده، ثم قصد قبره. موضع القدوة التفاتُه إلى الشخص الذي غاب.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 956", "https://sunnah.com/muslim:956"),
            ),
        ))
        add(Remembrance(
            id = "C399", quran = false,
            title = "امشِ مع أبطأ رفاقك",
            deed = "قد تمضي المجموعة في الطريق ويبقى كبير السنّ وحده في الخلف. ارجع إليه وامشِ بجانبه على مهل حتى تصلَا معًا.",
            text = "يتخلف في المسير، فيزجي الضعيف، ويردف، ويدعو له",
            reference = "رياض الصالحين، 971 · سنن أبي داود، 2639",
            attribution = "من وصف جابر لسفر النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/173",
            sourceNote = "معنى «يزجي الضعيف» يعينه على السير. وذكر الشرح أن النبي ﷺ كان يتفقّد المتأخّرين. وحسّن النووي إسناد الخبر.",
            sourceLinks = listOf(
                DhikrSourceLink("سنن أبي داود، 2639", "https://sunnah.com/abudawud:2639"),
            ),
        ))
        add(Remembrance(
            id = "C400", quran = false,
            title = "اكتب ما يحتاج أهلك أن يعرفوه بعدك",
            deed = "قد تكون عندك أمانة لا يعرف صاحبَها أحدٌ من أهلك. اكتب لمن هي وأين وضعتها حتى يتمكّنوا من ردّها إن متّ قبلهم.",
            text = "إلا ووصيته مكتوبة عنده",
            reference = "رياض الصالحين، 575 · صحيح البخاري، 2738",
            attribution = "من قول النبي ﷺ فيمن له شيء يوصي فيه",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/69",
            sourceNote = "ورد الحديث فيمن له شيء يوصي فيه. وبيان الوديعة مثال لحقّ قد يضيع إذا بقي خبره في الذاكرة وحدها.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2738", "https://sunnah.com/bukhari:2738"),
            ),
        ))
        add(Remembrance(
            id = "C401", quran = false,
            title = "لا تجعل كل لقاء موعظة",
            deed = "إذا جلست مع أولادك فدع لهم وقتًا يحكون فيه ما يشغلهم. اختر لتذكيرهم لحظة يقبلون فيها على كلامك.",
            text = "مخافة السآمة علينا",
            reference = "رياض الصالحين، 699 · صحيح البخاري، 70",
            attribution = "من كلام ابن مسعود في وصف هدي النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/95",
            sourceNote = "طلب رجل من ابن مسعود أن يعظهم كل يوم، فبيّن لماذا كان يتعاهدهم بالموعظة على فترات. المدار على حال السامع.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 70", "https://sunnah.com/bukhari:70"),
            ),
        ))
        add(Remembrance(
            id = "C402", quran = false,
            title = "تصدّق عن والدتك بعد وفاتها",
            deed = "إذا اشتقت إلى أمك بعد وفاتها، فتصدّق عنها بما تيسّر. سأل رجلٌ النبي ﷺ هل تؤجر أمّه إن تصدّق عنها، فأجابه بنعم.",
            text = "فهل لها أجر إن تصدقت عنها",
            reference = "رياض الصالحين، 948 · صحيح البخاري، 1388",
            attribution = "من سؤال الرجل للنبي ﷺ، فأجابه بنعم",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/166",
            sourceNote = "السائل أراد أن يتصدّق عن أمّه التي ماتت فجأة. أورد النووي القصة في باب الصدقة عن الميت والدعاء له.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1388", "https://sunnah.com/bukhari:1388"),
            ),
        ))
        add(Remembrance(
            id = "C403", quran = false,
            title = "احفظ مكان من قام لحاجة",
            deed = "قام صاحبك ليأتي بكأس ماء فجلست مكانه. إذا رجع فدع له المقعد من غير أن تُلجئه إلى المطالبة به.",
            text = "إذا قام أحدكم من مجلس ثم رجع إليه، فهو أحق به",
            reference = "رياض الصالحين، 826 · صحيح مسلم، 2179",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/133",
            sourceNote = "يتعلّق الحقّ هنا بمن فارق مكانه لحاجة عارضة ثم عاد إليه. أمّا من أنهى جلسته وانصرف فله حال أخرى.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 2179", "https://sunnah.com/muslim:2179"),
            ),
        ))
        add(Remembrance(
            id = "C404", quran = false,
            title = "استدرك وِرد الليل إذا غلبك النوم",
            deed = "غلبك النوم قبل أن تقرأ ما اعتدته من القرآن ليلًا؟ اقرأ ما فاتك بين صلاة الفجر وصلاة الظهر، فقد ورد الأجر لمن تداركه في هذا الوقت.",
            text = "فقرأه ما بين صلاة الفجر وصلاة الظهر",
            reference = "رياض الصالحين، 153 · صحيح مسلم، 747",
            attribution = "من قول النبي ﷺ فيمن نام عن حزبه",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/19",
            sourceNote = "وعد الحديث من نام عن حزبه أو عن بعضه ثم قرأه في الوقت المذكور بأن يُكتب له كأنما قرأه من الليل.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 747", "https://sunnah.com/muslim:747"),
            ),
        ))
        add(Remembrance(
            id = "C405", quran = false,
            title = "اسأل أهل المريض عن حاله",
            deed = "قد يتعب المريض من كثرة الاتصالات. اسأل من يرعاه كيف أصبح اليوم، وبلّغه سلامك إذا استراح.",
            text = "كيف أصبح رسول الله",
            reference = "رياض الصالحين، 910 · صحيح البخاري، 4447",
            attribution = "من سؤال الناس لعليّ عن النبي ﷺ في مرضه",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/150",
            sourceNote = "خرج عليّ من عند النبي ﷺ في مرضه فسأله الناس عن حاله. يُستفاد من فعلهم سبيلٌ للسؤال حين تشقّ الزيارة.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 4447", "https://sunnah.com/bukhari:4447"),
            ),
        ))
        add(Remembrance(
            id = "C406", quran = false,
            title = "امدح بما تعرفه من صاحبك",
            deed = "إذا سُئلت عن زميل فقل مثلًا «عاملتُه فوجدته أمينًا». اذكر ما تعرفه من عمله، ودع ما في قلبه إلى الله.",
            text = "وحسيبه الله",
            reference = "رياض الصالحين، 1789 · صحيح البخاري، 6061",
            attribution = "من إرشاد النبي ﷺ لمن يمدح أحدًا",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/364",
            sourceNote = "أرشد الحديث المادح إلى قول «أحسب» فيما يراه من الخير. هذا أدب الثناء عندما يحتاج الإنسان إلى تزكية غيره.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6061", "https://sunnah.com/bukhari:6061"),
            ),
        ))
        add(Remembrance(
            id = "C407", quran = false,
            title = "إذا شُتمت وأنت صائم فقل إنّي صائم",
            deed = "إذا استفزّك أحد في يوم صومك، فقل «إنّي صائم» ودَع المشادّة تقف عند هذا الحدّ.",
            text = "فليقل: إني صائم",
            reference = "رياض الصالحين، 1240 · صحيح البخاري، 1894",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/227",
            sourceNote = "ذكر الحديث حال اعتداء الآخر بالسبّ أو القتال. المقصود هنا كيف يحفظ الصائم لسانه في هذه اللحظة.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1894", "https://sunnah.com/bukhari:1894"),
            ),
        ))
        add(Remembrance(
            id = "C408", quran = false,
            title = "لا تُثقل على من يستضيفك",
            deed = "قد يستحي قريبك أن يقول إن إقامتك عنده شقّت عليه. إذا عرفت أن ما عنده لا يكفي لضيافتك، فرتّب رجوعك أو ابحث عن مكان آخر.",
            text = "يقيم عنده ولا شيء له يقريه به",
            reference = "رياض الصالحين، 707 · صحيح مسلم، 48",
            attribution = "من بيان النبي ﷺ لحال الضيف الذي يُحرج مضيفه",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/98",
            sourceNote = "سأل الصحابة كيف يُوقع الضيفُ مضيفَه في الإثم، فذكر النبي ﷺ إقامته عند من لا يجد ما يقدّم له. اللفظ من رواية مسلم.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 48", "https://sunnah.com/muslim:48c"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC409() {
        add(Remembrance(
            id = "C409", quran = false,
            title = "اشرح مظلمتك لمن يقدر على إنصافك",
            deed = "إذا احتجت إلى من ينصفك، فاشرح له ما وقع بقدر ما يحتاج إلى معرفته. تستطيع أن تذكر الشخص المعنيّ حين يتوقّف ردّ حقّك على ذلك.",
            text = "إن أبا سفيان رجل شحيح",
            reference = "رياض الصالحين، 1535 · صحيح البخاري، 5364",
            attribution = "من كلام هند وهي تستفتي النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/260",
            sourceNote = "ذكرت هند شحّ زوجها لتسأل عن النفقة. عقد النووي الباب لصور منها التظلّم والاستفتاء، فيُقتصر على ما يخدم الغرض.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 5364", "https://sunnah.com/bukhari:5364"),
            ),
        ))
        add(Remembrance(
            id = "C410", quran = false,
            title = "سلّم حين تغادر المجلس",
            deed = "انتهت زيارتك وقمت تلبس معطفك. التفت إلى من بقي في المجلس وقل «السلام عليكم» كما فعلت عند دخولك.",
            text = "فإذا أراد أن يقوم فليسلم",
            reference = "رياض الصالحين، 869 · سنن أبي داود، 5208",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/143",
            sourceNote = "جمع الحديث بين السلام عند الانتهاء إلى المجلس والسلام عند مفارقته. ونقل النووي تحسين الترمذي له.",
            sourceLinks = listOf(
                DhikrSourceLink("سنن أبي داود، 5208", "https://sunnah.com/abudawud:5208"),
            ),
        ))
        add(Remembrance(
            id = "C411", quran = false,
            title = "احتسب وقت انتظار الصلاة",
            deed = "وصلت إلى المسجد قبل الإقامة وجلست تنتظر الجماعة. تذكّر أن هذا الوقت يُكتب لك فيه أجر الصلاة ما دامت الصلاة هي التي تُبقيك هناك.",
            text = "لا يزال أحدكم في صلاة ما دامت الصلاة تحبسه",
            reference = "رياض الصالحين، 1061 · صحيح البخاري، 659",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/194",
            sourceNote = "قيّد الحديث الفضل بأن تكون الصلاة هي التي تمنع المنتظر من الرجوع إلى أهله.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 659", "https://sunnah.com/bukhari:659"),
            ),
        ))
        add(Remembrance(
            id = "C412", quran = false,
            title = "إذا سقيتَ الجماعة فاشرب آخرهم",
            deed = "حين تحمل الماء إلى المائدة، ناول الجالسين أكوابهم أولًا، ثم صبّ لنفسك بعدما يشربون.",
            text = "ساقي القوم آخرهم شربا",
            reference = "رياض الصالحين، 773 · جامع الترمذي، 1894",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/119",
            sourceNote = "خصّ الحديث من يتولّى السقاية بهذا الأدب. ونقل النووي عن الترمذي قوله «حديث حسن صحيح».",
            sourceLinks = listOf(
                DhikrSourceLink("جامع الترمذي، 1894", "https://sunnah.com/tirmidhi:1894"),
            ),
        ))
        add(Remembrance(
            id = "C413", quran = false,
            title = "يجوز لك أن تقول إنك تتألّم",
            deed = "إذا سألك من يرعاك أين يؤلمك، فأخبره بصدق. تستطيع أن تصف شدّة وجعك وأن تصبر على ما أصابك.",
            text = "بل أنا وارأساه",
            reference = "رياض الصالحين، 916 · صحيح البخاري، 5666",
            attribution = "من جواب النبي ﷺ لعائشة حين شكت وجع رأسها",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/153",
            sourceNote = "أورد النووي حديث عائشة في جواز إخبار المريض بوجعه. وفرّق الشرح بين وصف ما يجده الإنسان والتسخّط.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 5666", "https://sunnah.com/bukhari:5666"),
            ),
        ))
        add(Remembrance(
            id = "C414", quran = false,
            title = "اسمع لمن جاء يطالب بحقّه",
            deed = "إذا ذكّرك أحد بدَين عليك واشتدّ صوته، فاسمع ما يقوله وأجبه عن حقّه. لا تجعل ضيقك من لهجته ذريعة لتجاهل ما له عندك.",
            text = "دعوه، فإن لصاحب الحق مقالا",
            reference = "رياض الصالحين، 1367 · صحيح البخاري، 2306",
            attribution = "من قول النبي ﷺ لأصحابه",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/244",
            sourceNote = "همّ الصحابة بالرجل لشدّته في الطلب، فأمرهم النبي ﷺ أن يدَعوه يتكلم. النصيحة موجّهة إلى من عليه الحقّ.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2306", "https://sunnah.com/bukhari:2306"),
            ),
        ))
        add(Remembrance(
            id = "C415", quran = false,
            title = "إذا رأيت حلمًا يزعجك فاستعذ بالله",
            deed = "إذا استيقظت من حلم أفزعك، فاستعذ بالله من شرّه ودعه يمضي. لا تحتاج إلى إرساله في مجموعة العائلة بحثًا عن تفسير.",
            text = "فليستعذ من شرها، ولا يذكرها لأحد",
            reference = "رياض الصالحين، 841 · صحيح البخاري، 6985",
            attribution = "من قول النبي ﷺ في الرؤيا المكروهة",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/134",
            sourceNote = "ورد الإرشاد في الرؤيا التي يكرهها الإنسان، وقرن الاستعاذة بترك التحديث بها.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6985", "https://sunnah.com/bukhari:6985"),
            ),
        ))
        add(Remembrance(
            id = "C416", quran = false,
            title = "أعِن صائمًا على فطره",
            deed = "تعرف طالبًا يصوم بعيدًا عن أسرته؟ ادعه إلى إفطارك أو أوصل إليه وجبة عند المغرب. وعد النبي ﷺ من فطّر صائمًا بمثل أجره.",
            text = "من فطر صائما كان له مثل أجره",
            reference = "رياض الصالحين، 1265 · جامع الترمذي، 807",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/235",
            sourceNote = "نصّ الحديث على أن أجر الصائم نفسه كامل. ونقل النووي عن الترمذي قوله «حديث حسن صحيح».",
            sourceLinks = listOf(
                DhikrSourceLink("جامع الترمذي، 807", "https://sunnah.com/tirmidhi:807"),
            ),
        ))
        add(Remembrance(
            id = "C417", quran = false,
            title = "استأذن قبل أن تجلس بين اثنين",
            deed = "وجدت فراغًا ضيّقًا بين شخصين يتحدّثان. اسألهما إن كان يناسبهما أن تجلس بينهما، وخذ مكانًا آخر إذا أرادا البقاء معًا.",
            text = "لا يحل لرجل أن يفرق بين اثنين إلا بإذنهما",
            reference = "رياض الصالحين، 829 · سنن أبي داود، 4845",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/133",
            sourceNote = "توسعة المجلس للداخل أدب، ومراعاة إذن من سيفترقان بجلوسه أدب آخر. ونقل النووي تحسين الترمذي للحديث.",
            sourceLinks = listOf(
                DhikrSourceLink("سنن أبي داود، 4845", "https://sunnah.com/abudawud:4845"),
            ),
        ))
        add(Remembrance(
            id = "C418", quran = false,
            title = "اعرض على رفيق السفر مقعدًا شاغرًا",
            deed = "إذا كنتم عائدين من سفر وفي سيارتك مكان شاغر، فاعرضه على رفيق لا يجد ما يركب. قد يستحي أن يطلب منك ذلك.",
            text = "من كان معه فضل ظهر، فليعد به على من لا ظهر له",
            reference = "رياض الصالحين، 969 · صحيح مسلم، 1728",
            attribution = "من قول النبي ﷺ لرفقته في السفر",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/173",
            sourceNote = "فضل الظهر ما زاد مما يُركب. وفي الخبر التفت رجل حوله، فدعا النبي ﷺ إلى بذل فائض المركب والزاد.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 1728", "https://sunnah.com/muslim:1728"),
            ),
        ))
        add(Remembrance(
            id = "C419", quran = false,
            title = "غطِّ فمك حين تعطس",
            deed = "إذا أحسست بالعطاس وأنت بين الناس فغطِّ فمك بمنديل أو بثوبك، واخفض صوتك ما استطعت.",
            text = "إذا عطس وضع يده أو ثوبه على فيه",
            reference = "رياض الصالحين، 882 · سنن أبي داود، 5029",
            attribution = "من وصف أبي هريرة لعطاس النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/146",
            sourceNote = "وصف أبو هريرة ستر النبي ﷺ فمه وخفض صوته. والمنديل من تطبيقات الستر. ونقل النووي قول الترمذي فيه «حديث حسن صحيح».",
            sourceLinks = listOf(
                DhikrSourceLink("سنن أبي داود، 5029", "https://sunnah.com/abudawud:5029"),
            ),
        ))
        add(Remembrance(
            id = "C420", quran = false,
            title = "استوِ مع من بجانبك في صفّ الصلاة",
            deed = "قبل أن تكبّر مع الجماعة، انظر إلى موضعك بجانب من يصلّي معك. إن كنت متقدّمًا أو متأخّرًا فاستوِ معه برفق.",
            text = "سووا صفوفكم",
            reference = "رياض الصالحين، 1087 · صحيح البخاري، 723",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/198",
            sourceNote = "ربط الحديث تسوية الصفّ بتمام الصلاة. يبدأ التطبيق بضبط المصلّي موضعه هو.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 723", "https://sunnah.com/bukhari:723"),
            ),
        ))
        add(Remembrance(
            id = "C421", quran = false,
            title = "لا تؤيّد كل فريق ضدّ الآخر",
            deed = "يشتكي إليك صديقان مختلفان. اسمع لكلّ منهما، واحذر أن تطعن في كلّ واحد إذا جلست مع الآخر طلبًا لرضاه.",
            text = "الذي يأتي هؤلاء بوجه، وهؤلاء بوجه",
            reference = "رياض الصالحين، 1540 · صحيح البخاري، 6058",
            attribution = "من وصف النبي ﷺ لذي الوجهين",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/263",
            sourceNote = "الذمّ للمخادعة بين الناس. الاستماع للطرفين وإصلاح ما بينهما بالخير لهما مقصد آخر.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6058", "https://sunnah.com/bukhari:6058"),
            ),
        ))
        add(Remembrance(
            id = "C422", quran = false,
            title = "اسأل الله بصالح عمل أخلصت فيه",
            deed = "حين تضيق بك الحال، تذكّر معروفًا فعلته ترجو به رضا الله وحده. اسأل الله أن يفرّج عنك إن كنت قد أخلصت له فيه.",
            text = "اللهم إن كنت فعلت ذلك ابتغاء وجهك",
            reference = "رياض الصالحين، 12 · صحيح البخاري، 2272",
            attribution = "من دعاء أحد أصحاب الغار في خبر النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/5",
            sourceNote = "حكى النبي ﷺ دعاء الثلاثة حين سدّت الصخرة باب الغار. ذكر كل واحد منهم عملًا مختلفًا وسأل الله بإخلاصه فيه.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2272", "https://sunnah.com/bukhari:2272"),
            ),
        ))
        add(Remembrance(
            id = "C423", quran = false,
            title = "ابدأ الصغار بالسلام",
            deed = "إذا مررت بأطفال الحيّ فقل لهم «السلام عليكم». حين تبدأهم بها يعرفون أن التحيّة تشملهم ويتعلّمونها منك.",
            text = "مر على صبيان، فسلم عليهم",
            reference = "رياض الصالحين، 862 · صحيح البخاري، 6247",
            attribution = "من خبر أنس بن مالك واقتدائه بالنبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/140",
            sourceNote = "سلّم أنس على الصبيان ثم بيّن أنه رأى النبي ﷺ يفعل ذلك. الفعل المذكور في الشاهد فعل أنس.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6247", "https://sunnah.com/bukhari:6247"),
            ),
        ))
        add(Remembrance(
            id = "C424", quran = false,
            title = "عُد إلى أهلك إذا قضيت حاجتك من السفر",
            deed = "انتهى عملك في مدينة أخرى وأمكنك الرجوع إلى أهلك اليوم. بادر إليهم، فقد شقّ عليهم غيابك كما شقّ عليك السفر.",
            text = "فإذا قضى أحدكم نهمته من سفره، فليعجل إلى أهله",
            reference = "رياض الصالحين، 984 · صحيح البخاري، 1804",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/179",
            sourceNote = "علّق الحديث الحثّ على التعجيل بانقضاء الغرض من السفر، وذكر ما يصحب السفر من عناء.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1804", "https://sunnah.com/bukhari:1804"),
            ),
        ))
        add(Remembrance(
            id = "C425", quran = false,
            title = "لا تستردّ هديتك بعد خصام",
            deed = "أهديت صديقك شيئًا فقبضه، ثم وقع بينكما خلاف. دع الهدية له، ولا تطلب أن يعيدها ليبرهن على صداقته.",
            text = "الذي يعود في هبته كالكلب يرجع في قيئه",
            reference = "رياض الصالحين، 1612 · صحيح البخاري، 2589",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/289",
            sourceNote = "المثال هبة مقبوضة لصديق. وفي الباب تفصيل لهبة الوالد لولده، فلا تُعمَّم البطاقة على تلك المسألة.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 2589", "https://sunnah.com/bukhari:2589"),
            ),
        ))
        add(Remembrance(
            id = "C426", quran = false,
            title = "إذا سُئلت عند الباب فاذكر اسمك",
            deed = "ضغطت جرس البيت فسألك صاحبه عبر الجهاز «من معي؟». قل اسمك أو ما يعرفك به. قد تعرف أنت صوته ولا يعرف هو صوتك.",
            text = "«من ذا؟» فقلتُ أنا، فقال «أنا أنا؟!»",
            reference = "رياض الصالحين، 877 · صحيح البخاري، 6250",
            attribution = "من خبر جابر حين استأذن على النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/145",
            sourceNote = "استنكر النبي ﷺ جواب «أنا» حين لم يحصل به التعريف. وعقد النووي بابًا مستقلًّا للاسم أو الكنية التي يُعرَف بها المستأذن.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6250", "https://sunnah.com/bukhari:6250"),
            ),
        ))
        add(Remembrance(
            id = "C427", quran = false,
            title = "استرح إذا غلبك النعاس في قيام الليل",
            deed = "كنت تصلّي من الليل فغلبك النوم حتى اختلط عليك ما تقرأ. خذ قسطًا من الراحة، وعُد إلى صلاتك حين تعي ما تقول.",
            text = "إذا نعس أحدكم وهو يصلي، فليرقد حتى يذهب عنه النوم",
            reference = "رياض الصالحين، 147 · صحيح البخاري، 212",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/18",
            sourceNote = "ذكر الحديث أن الناعس قد يريد الاستغفار فيسبّ نفسه. اختير قيام الليل مثالًا واضحًا لا يلتبس بإخراج الفريضة عن وقتها.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 212", "https://sunnah.com/bukhari:212"),
            ),
        ))
        add(Remembrance(
            id = "C428", quran = false,
            title = "صُن لسانك عن سبّ الأموات",
            deed = "إذا جاء خبر وفاة من كانت بينكما خصومة قديمة، فكفّ عن شتمه. قد يقرأ ابنُه كلامك وهو في أوّل حزنه.",
            text = "لا تسبوا الأموات، فإنهم قد أفضوا إلى ما قدموا",
            reference = "رياض الصالحين، 1564 · صحيح البخاري، 1393",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/271",
            sourceNote = "قيّد النووي عنوان الباب بما يقع بغير حقّ ومصلحة شرعية. موضع النصيحة هو السباب، مع بقاء حقّ المظلوم في بيان مظلمته.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1393", "https://sunnah.com/bukhari:1393"),
            ),
        ))
        add(Remembrance(
            id = "C429", quran = false,
            title = "يسّر على الناس ما كان إليك من أمرهم",
            deed = "إذا كنت مسؤولًا عن معاملة واكتملت أوراقها، فأنهِها لمن ينتظرها. قد تكلّفه العودة غدًا سفرًا أو يومًا من عمله.",
            text = "ومن ولي من أمر أمتي شيئا، فرفق بهم، فارفق به",
            reference = "رياض الصالحين، 655 · صحيح مسلم، 1828",
            attribution = "من دعاء النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/82",
            sourceNote = "دعا النبي ﷺ لمن رفق بمن وُلّي شيئًا من أمرهم. المثال في رفع مشقّة يستطيع المسؤول رفعها ضمن صلاحياته.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 1828", "https://sunnah.com/muslim:1828a"),
            ),
        ))
        add(Remembrance(
            id = "C430", quran = false,
            title = "أطفئ النار قبل أن تنام",
            deed = "إذا انتهى المساء وبقيت شمعة مشتعلة، فأطفئها قبل أن تأوي إلى فراشك. وفي البيت النائم قد لا ينتبه أحد إذا امتدّ اللهب.",
            text = "لا تتركوا النار في بيوتكم حين تنامون",
            reference = "رياض الصالحين، 1652 · صحيح البخاري، 6293",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/304",
            sourceNote = "المثال لهب ظاهر يخشى امتداده. وجاء في الباب نفسه خبر احتراق بيت بالمدينة.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6293", "https://sunnah.com/bukhari:6293"),
            ),
        ))
        add(Remembrance(
            id = "C431", quran = false,
            title = "اسأل الله المغفرة بقلب عازم",
            deed = "حين تطلب المغفرة فقل «اللهم اغفر لي». اسأله وأنت راغب في عطائه، ودَع عبارة «اغفر لي إن شئت».",
            text = "إذا دعا أحدكم فليعزم المسألة",
            reference = "رياض الصالحين، 1744 · صحيح البخاري، 6338",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/336",
            sourceNote = "النهي عن تعليق سؤال الله بمشيئته بهذه الصيغة. أمّا الاستخارة في أمر يخفى خيره على العبد فلها دعاؤها.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 6338", "https://sunnah.com/bukhari:6338"),
            ),
        ))
        add(Remembrance(
            id = "C432", quran = false,
            title = "تسحّر قبل يوم الصوم",
            deed = "إذا كنت تنوي الصوم غدًا، فهيّئ قبل أن تنام ما يتيسّر لك من السحور. فيه بركة أخبر بها النبي ﷺ.",
            text = "فإن في السحور بركة",
            reference = "رياض الصالحين، 1229 · صحيح البخاري، 1923",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/225",
            sourceNote = "عقد النووي الباب لفضل السحور وتأخيره ما لم يُخشَ طلوع الفجر.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1923", "https://sunnah.com/bukhari:1923"),
            ),
        ))
    }

    private fun MutableList<Remembrance>.addC433() {
        add(Remembrance(
            id = "C433", quran = false,
            title = "عجّل فطرك إذا غربت الشمس",
            deed = "إذا تحقّقت من غروب الشمس فأفطر بما تيسّر. إن كانت المائدة لم تجهز بعد، فيمكنك أن تبدأ بشربة ماء.",
            text = "لا يزال الناس بخير ما عجلوا الفطر",
            reference = "رياض الصالحين، 1233 · صحيح البخاري، 1957",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/226",
            sourceNote = "جاء فضل التعجيل هنا، وبيّنت روايات الباب أن وقته غروب الشمس.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 1957", "https://sunnah.com/bukhari:1957"),
            ),
        ))
        add(Remembrance(
            id = "C434", quran = false,
            title = "إذا أُقيمت الصلاة فالتحق بالفريضة",
            deed = "دخلت المسجد والمؤذّن يقيم الصلاة. توجّه إلى صفّ الجماعة مباشرة، ودع ابتداء ركعتي تحيّة المسجد في هذه اللحظة.",
            text = "إذا أقيمت الصلاة فلا صلاة إلا المكتوبة",
            reference = "رياض الصالحين، 1759 · صحيح مسلم، 710",
            attribution = "من قول النبي ﷺ",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/348",
            sourceNote = "الموقف المحدّد ابتداء النافلة بعد الإقامة. من كان في صلاة بالفعل فمسألته تحتاج إلى تفصيل مستقل.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 710", "https://sunnah.com/muslim:710a"),
            ),
        ))
        add(Remembrance(
            id = "C435", quran = false,
            title = "اعمل بآية ممّا قرأت",
            deed = "مررت في قراءتك بأمر الله بصلة الرحم وتذكّرت قريبًا طال انقطاعك عنه. بعد أن تغلق المصحف، اتصل به واسأل عنه.",
            text = "الذين كانوا يعملون به في الدنيا",
            reference = "رياض الصالحين، 992 · صحيح مسلم، 805",
            attribution = "من وصف النبي ﷺ لأهل القرآن",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/184",
            sourceNote = "وصف الحديث أهل القرآن الذين يؤتى بهم يوم القيامة بأنهم كانوا يعملون به. الاتصال بقريب تطبيق لهذا الوصف.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح مسلم، 805", "https://sunnah.com/muslim:805"),
            ),
        ))
        add(Remembrance(
            id = "C436", quran = false,
            title = "ارفع من الركوع بعد إمامك",
            deed = "وأنت تصلّي خلف الإمام، انتظر حتى يرفع من الركوع أو السجود ثم ارفع بعده. لا تستبق حركته وإن كنت تعرف ما سيأتي.",
            text = "إذا رفع رأسه قبل الإمام",
            reference = "رياض الصالحين، 1751 · صحيح البخاري، 691",
            attribution = "من تحذير النبي ﷺ من مسابقة الإمام",
            sourceUrl = "https://riyadh.islamenc.com/ar/page/341",
            sourceNote = "جاء الوعيد في رفع المأموم رأسه قبل الإمام. وبيّن الشرح أن المتابعة تكون بالحركة بعد حركته.",
            sourceLinks = listOf(
                DhikrSourceLink("صحيح البخاري، 691", "https://sunnah.com/bukhari:691"),
            ),
        ))
    }
}
