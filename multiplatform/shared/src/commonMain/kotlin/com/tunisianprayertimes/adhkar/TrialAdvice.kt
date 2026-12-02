package com.tunisianprayertimes.adhkar

import com.tunisianprayertimes.adhkar.DeathRemembranceTexts.Remembrance

internal object TrialAdvice {
    val readings = listOf(
        Remembrance(
            id = "T001", quran = true,
            title = "أظهر صدق إيمانك بعملك",
            deed = "إذا شقّ عليك أن تفعل ما تعلم أنه حقّ، فتذكّر أن الله يمتحن من قال «آمنا». افعل ما تقدر عليه من الحقّ في هذا الموقف، فبهذا يظهر صدق ما تؤمن به.",
            text = "",
            reference = "سورة العنكبوت، الآيتان 1–2 · العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceNote = "تبدأ الآية الأولى في العدّ المدني الأخير بالحروف المقطّعة، وفيها سؤال «أحسب الناس». يبيّن السعدي أن الامتحان يظهر صدق الإيمان عند الشدائد وعند ورود الشبهات والشهوات.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · العنكبوت 2", "https://quran.ksu.edu.sa/tafseer/saadi/sura29-aya2.html"),
                DhikrSourceLink("تفسير ابن كثير · العنكبوت 3", "https://quran.ksu.edu.sa/tafseer/katheer/sura29-aya3.html"),
            ),
        ),
        Remembrance(
            id = "T002", quran = true,
            title = "أصلح ما كشفه البلاء في قلبك",
            deed = "قد تكشف لك الشدّة تعلّقًا بمدح الناس أو سوء ظنٍّ لم تنتبه إليه من قبل. اسأل الله أن يطهّر قلبك، واختر عملًا تُصلح به ما ظهر لك.",
            text = "",
            reference = "سورة آل عمران، الآية 154 · مقتطف، رواية قالون",
            attribution = "قال الله تعالى",
            sourceNote = "في سياق أُحد تذكر الآية ظهور ما في الصدور وتمحيص ما في القلوب. ويشرح ابن عاشور أن الظنون والعقائد تحتاج إلى التمحيص لتكون مصدر خير.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن عاشور · آل عمران 154", "https://www.islamweb.net/ar/library/content/61/481/?idfrom=475&idto=475"),
                DhikrSourceLink("تفسير السعدي · آل عمران 154", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya154.html"),
            ),
        ),
        Remembrance(
            id = "T003", quran = false,
            title = "ارجُ رفعة الدرجة في البلاء",
            deed = "إذا طال وجعك، فتذكّر أن النبي ﷺ ذكر من ثمرات ما يصيب المسلم أن تُكتب له به درجة وتُمحى عنه خطيئة، حتى في الشوكة التي يشاكها.",
            text = "ما من مسلمٍ يُشاك شوكةً فما فوقها إلا كُتبت له بها درجةٌ ومُحيت عنه بها خطيئةٌ.",
            reference = "صحيح مسلم، 2572 · مقتطف من حديث عائشة",
            attribution = "قال رسول الله ﷺ",
            sourceUrl = "https://sunnah.com/muslim:2572a",
            sourceNote = "ذكر ابن كثير عند تفسير التمحيص تكفير الذنوب ورفع الدرجات بحسب ما أصاب المؤمنين.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن كثير · آل عمران 141", "https://quran.ksu.edu.sa/tafseer/katheer/sura3-aya141.html"),
            ),
        ),
        Remembrance(
            id = "T004", quran = true,
            title = "تدارك خطأك بعد العثرة",
            deed = "ذكر الله ما وقع يوم أُحد من تنازع وعصيان، وذكّر المؤمنين بعفوه عنهم. إذا ظهر لك بعد عثرةٍ خطأٌ منك، فاستغفر الله وبادر إلى إصلاح ما تستطيع إصلاحه.",
            text = "",
            reference = "سورة آل عمران، الآية 152 · مقتطف، رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · آل عمران 152", "https://quran.ksu.edu.sa/tafseer/saadi/sura3-aya152.html"),
            ),
        ),
        Remembrance(
            id = "T005", quran = false,
            title = "اثبت على دينك عند البلاء",
            deed = "حين اشتدّ الأذى على خبّاب بن الأرتّ وأصحابه، طلبوا من النبي ﷺ أن يدعو الله لهم. فذكّرهم بمن ثبت على دينه من المؤمنين قبلهم، وبشّرهم بأن الله سيُتمّ هذا الأمر. إذا أوذيت بسبب إيمانك، فاسأل الله أن يرفع عنك الأذى وأن يثبّتك على دينه.",
            text = "وَمَا يَصُدُّهُ ذَلِكَ عَنْ دِينِهِ.",
            reference = "صحيح البخاري، 3612 · مقتطف من حديث خبّاب بن الأرتّ",
            attribution = "من حديث النبي ﷺ",
            sourceUrl = "https://sunna.alifta.gov.sa/BookToc/ViewMatnPage?BookID=1&mainId=5672",
            sourceNote = "أورد القرطبي حديث خبّاب عند تفسير ابتلاء المؤمنين في أول سورة العنكبوت.",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير القرطبي · العنكبوت 3", "https://quran.ksu.edu.sa/tafseer/qortobi/sura29-aya3.html"),
            ),
        ),
        Remembrance(
            id = "T006", quran = true,
            title = "تذكّر أن الشدّة بلغت الرسل",
            deed = "بلغ البلاء برسولٍ ومن آمن معه أن قالوا «متى نصر الله». إذا أثقلك الانتظار، فتذكّر أن المؤمن قد تشتدّ عليه المحنة حتى يستبطئ الفرج، وواصل سؤال الله العون.",
            text = "",
            reference = "سورة البقرة، الآية 212 · مقتطف، العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الطبري · البقرة 214", "https://quran.ksu.edu.sa/tafseer/tabary/sura2-aya214.html"),
            ),
        ),
        Remembrance(
            id = "T007", quran = true,
            title = "اسأل الله هداية القلب عند المصيبة",
            deed = "حين يقع ما لا تملك ردَّه، تذكّر أنه وقع بقدر الله. اسأله أن يهدي قلبك إلى الثبات، ثم انظر إلى ما تستطيع فعله الآن.",
            text = "",
            reference = "سورة التغابن، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الطبري · التغابن 11", "https://quran.ksu.edu.sa/tafseer/tabary/sura64-aya11.html"),
                DhikrSourceLink("تفسير السعدي · التغابن 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura64-aya11.html"),
            ),
        ),
        Remembrance(
            id = "T008", quran = true,
            title = "اثبت على الحقّ حين يضغط عليك الناس",
            deed = "إذا عيّرك أحد بسبب طاعة أو ضغط عليك لتتركها، فاطلب عون الله، واستعن بمن يعينك على الثبات، وخذ بما يدفع عنك الأذى.",
            text = "",
            reference = "سورة العنكبوت، الآية 9 · مقتطف، العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · العنكبوت 10", "https://quran.ksu.edu.sa/tafseer/saadi/sura29-aya10.html"),
            ),
        ),
        Remembrance(
            id = "T009", quran = false,
            title = "انظر إلى المبتلى برحمة",
            deed = "كان الأنبياء أشدّ الناس بلاءً. فإذا رأيت أحدًا اشتدّ عليه البلاء، فادعُ له واسأله عمّا يعينه، ودع سريرته وعاقبة أمره لله.",
            text = "الأنبياءُ ثم الأمثلُ فالأمثلُ.",
            reference = "جامع الترمذي، 2398 · قال الترمذي: حسن صحيح",
            attribution = "من جواب النبي ﷺ حين سُئل أيّ الناس أشدّ بلاءً",
            sourceUrl = "https://sunnah.com/tirmidhi:2398",
        ),
        Remembrance(
            id = "T010", quran = false,
            title = "سل الله العافية والثبات",
            deed = "كان النبي ﷺ يسأل الله العافية صباحًا ومساءً. فاسأل الله أن يعافيك، وإذا نزل بك ما يشقّ عليك، فاسأله أن يرفعه عنك وأن يعينك على الصبر.",
            text = "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ.",
            reference = "سنن أبي داود، 5074 · مقتطف من دعاء الصباح والمساء",
            attribution = "من دعاء النبي ﷺ",
            sourceUrl = "https://sunnah.com/abudawud:5074",
            sourceLinks = listOf(
                DhikrSourceLink("سؤال العافية والصبر · صحيح البخاري 2966", "https://sunnah.com/bukhari:2966"),
            ),
        ),
        Remembrance(
            id = "T011", quran = false,
            title = "أعِن غيرك على الثبات",
            deed = "في قصة الأخدود، تردّدت أمٌّ عند النار ومعها صبيّها. إذا رأيت من أثقلته الفتنة، فقف معه، وذكّره برفق بما يعينه على الثبات.",
            text = "يَا أُمَّهِ اصْبِرِي فَإِنَّكِ عَلَى الْحَقِّ.",
            reference = "صحيح مسلم، 3005 · مقتطف من حديث قصة الأخدود",
            attribution = "من كلام الصبيّ لأمّه كما رواه النبي ﷺ",
            sourceUrl = "https://sunnah.com/muslim:3005",
        ),
        Remembrance(
            id = "T012", quran = true,
            title = "تذكّر الفوز الذي وعد الله به",
            deed = "تذكر سورة البروج ما لقيه المؤمنون عند الأخدود، ثم تعد أهل الإيمان والعمل الصالح بالجنّات وتسمّي ذلك «الفوز الكبير». إذا رأيت ظالمًا يغلب في الدنيا، فتذكّر ما وعد الله به المؤمنين في الآخرة.",
            text = "",
            reference = "سورة البروج، الآية 11 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير ابن كثير · البروج 8", "https://quran.ksu.edu.sa/tafseer/katheer/sura85-aya8.html"),
                DhikrSourceLink("تفسير السعدي · البروج 11", "https://quran.ksu.edu.sa/tafseer/saadi/sura85-aya11.html"),
            ),
        ),
        Remembrance(
            id = "T013", quran = true,
            title = "اطلب الصبر حين يشتدّ الخوف",
            deed = "لما آمن سحرة فرعون وهدّدهم، لجؤوا إلى الله بهذا الدعاء. إذا خفت أن تضعف أمام تهديد أو ضغط، فادعُ الله به.",
            text = "",
            reference = "سورة الأعراف، الآية 125 · مقتطف، العدّ المدني الأخير، رواية قالون",
            attribution = "من دعاء السحرة بعد إيمانهم كما حكاه الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الأعراف 126", "https://quran.ksu.edu.sa/tafseer/saadi/sura7-aya126.html"),
            ),
        ),
        Remembrance(
            id = "T014", quran = true,
            title = "ابتعد عمّا يعرّض دينك للفتنة",
            deed = "لجأ فتية الكهف إلى مأوى يحفظون فيه دينهم من أذى قومهم. إذا اشتدّ عليك الضغط في مكانٍ لتترك ما تؤمن به، فابحث عن مكان آمن واستعن بمن تثق به.",
            text = "",
            reference = "سورة الكهف، الآية 16 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · الكهف 16", "https://quran.ksu.edu.sa/tafseer/saadi/sura18-aya16.html"),
            ),
        ),
        Remembrance(
            id = "T015", quran = true,
            title = "اقرأ من قصص الرسل ما يثبّت قلبك",
            deed = "ذكر الله أن من حكمة قصِّ أخبار الرسل تثبيت فؤاد النبي ﷺ. إذا شعرت أنك وحدك في محنتك، فاقرأ قصة رسولٍ في القرآن، وتأمّل كيف استعان بالله وما فعله حين اشتدّ عليه البلاء.",
            text = "",
            reference = "سورة هود، الآية 119 · العدّ المدني الأخير، رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · هود 120", "https://quran.ksu.edu.sa/tafseer/saadi/sura11-aya120.html"),
            ),
        ),
        Remembrance(
            id = "T016", quran = false,
            title = "أكثِر من دعاء الثبات قبل الفتنة",
            deed = "كان النبي ﷺ يُكثر من هذا الدعاء. اجعل لك نصيبًا منه في أيام العافية أيضًا.",
            text = "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ.",
            reference = "جامع الترمذي، 2140 · قال الترمذي: حديث حسن",
            attribution = "من دعاء النبي ﷺ",
            sourceUrl = "https://sunnah.com/tirmidhi:2140",
        ),
        Remembrance(
            id = "T017", quran = true,
            title = "تذكّر رخصة الله عند الإكراه",
            deed = "استثنى الله من أُكره وقلبه مطمئن بالإيمان. فإذا أُكرهت على كلمةٍ تخالف ما في قلبك، فتذكّر أن الله يعلم ما في قلبك، وأنه جعل للمُكرَه رخصة.",
            text = "",
            reference = "سورة النحل، الآية 106 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير السعدي · النحل 106", "https://quran.ksu.edu.sa/tafseer/saadi/sura16-aya106.html"),
            ),
        ),
        Remembrance(
            id = "T018", quran = true,
            title = "اصبر",
            deed = "لا تجعل من شروط الصبر أن يكون البلاء من النوع الذي تحبه أو تتوقعه أو يتماشى مع مزاجك. " +
                "قد يبتليك الله فيما تحب في الوقت الذي لا تحب، فاثبت يا عبد الله واصبر واحتسب.",
            text = "",
            reference = "سورة البقرة، الآية 154 · رواية قالون",
            attribution = "قال الله تعالى",
            sourceLinks = listOf(
                DhikrSourceLink("تفسير الطبري · البقرة 155", "https://quran.ksu.edu.sa/tafseer/tabary/sura2-aya155.html"),
            ),
        ),
    )
}
