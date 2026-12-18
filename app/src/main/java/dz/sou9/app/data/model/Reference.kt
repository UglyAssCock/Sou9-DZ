package dz.sou9.app.data.model

// Generated from shared/*.json by scripts/gen_reference.py: edit the JSON, not this file.

object Wilayas {
    val all: List<Wilaya> = listOf(
        Wilaya(1, "Adrar", "أدرار"),
        Wilaya(2, "Chlef", "الشلف"),
        Wilaya(3, "Laghouat", "الأغواط"),
        Wilaya(4, "Oum El Bouaghi", "أم البواقي"),
        Wilaya(5, "Batna", "باتنة"),
        Wilaya(6, "Béjaïa", "بجاية"),
        Wilaya(7, "Biskra", "بسكرة"),
        Wilaya(8, "Béchar", "بشار"),
        Wilaya(9, "Blida", "البليدة"),
        Wilaya(10, "Bouira", "البويرة"),
        Wilaya(11, "Tamanrasset", "تمنراست"),
        Wilaya(12, "Tébessa", "تبسة"),
        Wilaya(13, "Tlemcen", "تلمسان"),
        Wilaya(14, "Tiaret", "تيارت"),
        Wilaya(15, "Tizi Ouzou", "تيزي وزو"),
        Wilaya(16, "Alger", "الجزائر"),
        Wilaya(17, "Djelfa", "الجلفة"),
        Wilaya(18, "Jijel", "جيجل"),
        Wilaya(19, "Sétif", "سطيف"),
        Wilaya(20, "Saïda", "سعيدة"),
        Wilaya(21, "Skikda", "سكيكدة"),
        Wilaya(22, "Sidi Bel Abbès", "سيدي بلعباس"),
        Wilaya(23, "Annaba", "عنابة"),
        Wilaya(24, "Guelma", "قالمة"),
        Wilaya(25, "Constantine", "قسنطينة"),
        Wilaya(26, "Médéa", "المدية"),
        Wilaya(27, "Mostaganem", "مستغانم"),
        Wilaya(28, "M'Sila", "المسيلة"),
        Wilaya(29, "Mascara", "معسكر"),
        Wilaya(30, "Ouargla", "ورقلة"),
        Wilaya(31, "Oran", "وهران"),
        Wilaya(32, "El Bayadh", "البيض"),
        Wilaya(33, "Illizi", "إليزي"),
        Wilaya(34, "Bordj Bou Arréridj", "برج بوعريريج"),
        Wilaya(35, "Boumerdès", "بومرداس"),
        Wilaya(36, "El Tarf", "الطارف"),
        Wilaya(37, "Tindouf", "تندوف"),
        Wilaya(38, "Tissemsilt", "تيسمسيلت"),
        Wilaya(39, "El Oued", "الوادي"),
        Wilaya(40, "Khenchela", "خنشلة"),
        Wilaya(41, "Souk Ahras", "سوق أهراس"),
        Wilaya(42, "Tipaza", "تيبازة"),
        Wilaya(43, "Mila", "ميلة"),
        Wilaya(44, "Aïn Defla", "عين الدفلى"),
        Wilaya(45, "Naâma", "النعامة"),
        Wilaya(46, "Aïn Témouchent", "عين تموشنت"),
        Wilaya(47, "Ghardaïa", "غرداية"),
        Wilaya(48, "Relizane", "غليزان"),
        Wilaya(49, "Timimoun", "تيميمون"),
        Wilaya(50, "Bordj Badji Mokhtar", "برج باجي مختار"),
        Wilaya(51, "Ouled Djellal", "أولاد جلال"),
        Wilaya(52, "Béni Abbès", "بني عباس"),
        Wilaya(53, "In Salah", "عين صالح"),
        Wilaya(54, "In Guezzam", "عين قزام"),
        Wilaya(55, "Touggourt", "تقرت"),
        Wilaya(56, "Djanet", "جانت"),
        Wilaya(57, "El M'Ghair", "المغير"),
        Wilaya(58, "El Meniaa", "المنيعة"),
    )

    private val byCode = all.associateBy { it.code }
    fun byCode(code: Int?): Wilaya? = code?.let { byCode[it] }
}

object Categories {
    val all: List<Category> = listOf(
        Category("smartphones", "Smartphones", "هواتف ذكية", accent = 0),
        Category("electronics", "Électronique", "إلكترونيات", accent = 1),
        Category("computers-gaming", "Informatique & Gaming", "إعلام آلي وألعاب", accent = 2),
        Category("home-appliances", "Électroménager", "أجهزة منزلية", accent = 3),
        Category("fashion", "Mode & Vêtements", "ملابس وأزياء", accent = 4),
        Category("furniture", "Meubles", "أثاث", accent = 5),
        Category("groceries", "Épicerie", "بقالة", accent = 6),
        Category("beauty", "Beauté & Soins", "تجميل وعناية", accent = 7),
        Category("automotive", "Auto & Moto", "سيارات ودراجات", accent = 8),
        Category("sports", "Sport", "رياضة", accent = 9),
    )

    private val bySlug = all.associateBy { it.slug }
    fun bySlug(slug: String?): Category? = slug?.let { bySlug[it] }
}
