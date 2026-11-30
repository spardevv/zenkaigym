package com.zenkaigym.data

import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.FoodCategory.CARB
import com.zenkaigym.data.entity.FoodCategory.OTHER
import com.zenkaigym.data.entity.FoodCategory.PROTEIN
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.MealType.BREAKFAST
import com.zenkaigym.data.entity.MealType.DINNER
import com.zenkaigym.data.entity.MealType.LUNCH
import com.zenkaigym.data.entity.MealType.SNACK_AM
import com.zenkaigym.data.entity.MealType.SNACK_PM
import com.zenkaigym.data.entity.MealType.SUPPER

/** Ingrediente de uma receita do catálogo: o nome do alimento (como no catálogo de alimentos) e as gramas. */
data class CatalogIngredient(val food: String, val grams: Int)

/**
 * Receita pronta do app. Os textos ficam em português e são traduzidos na tela (ver RecipeTexts);
 * [yieldGrams] é o peso pronto do lote de referência descrito pelos ingredientes.
 */
data class CatalogRecipe(
    val key: String,
    val name: String,
    val category: FoodCategory,
    val unit: Pair<String, Double>?,
    val yieldGrams: Int,
    val meals: Set<MealType>,
    val ingredients: List<CatalogIngredient>,
    val steps: List<String>,
    val storage: String
)

/**
 * Receitas fit que vêm com o app: marmitas que aguentam geladeira e micro-ondas (pensadas para quem cozinha em
 * lote no domingo e na quarta), cafés, lanches e ceias. Os ingredientes usam os nomes de [FoodExamples] ou de
 * [extraIngredients]; ao adicionar uma receita, o app cria os que o usuário ainda não tem.
 */
object RecipeCatalog {
    private const val FRANGO = "Peito de frango grelhado"
    private const val OVO = "Ovo cozido"
    private const val BATATA = "Batata inglesa cozida"
    private const val CENOURA = "Cenoura cozida"
    private const val CEBOLA = "Cebola"
    private const val OLEO = "Óleo"
    private const val MOLHO = "Molho de tomate"
    private const val REQUEIJAO = "Requeijão cremoso"
    private const val LEITE = "Leite integral"
    private const val MUCARELA = "Muçarela"
    private const val AVEIA = "Aveia em flocos"
    private const val POLVILHO = "Polvilho doce"
    private const val BANANA = "Banana prata"

    private val main = setOf(LUNCH, DINNER)
    private val morning = setOf(BREAKFAST, SNACK_AM, SNACK_PM)

    /** Alimentos que as receitas usam e que não estão na lista pronta de alimentos (valores da tabela TACO). */
    val extraIngredients: List<Food> = listOf(
        food("Acém bovino sem gordura (cozido)", PROTEIN, 215.0, 27.3, 0.0, 10.9),
        food("Músculo bovino cozido", PROTEIN, 194.0, 31.9, 0.0, 6.7),
        food("Sobrecoxa de frango sem pele (cozida)", PROTEIN, 190.0, 26.0, 0.0, 8.7),
        food("Coxão mole cozido", PROTEIN, 219.0, 32.4, 0.0, 8.9),
        food("Pernil suíno assado", PROTEIN, 262.0, 32.1, 0.0, 13.9),
        food(LEITE, PROTEIN, 61.0, 3.2, 4.6, 3.3, "copo", 200.0),
        food(MUCARELA, PROTEIN, 330.0, 22.6, 3.0, 25.2, "fatia", 20.0),
        food(REQUEIJAO, PROTEIN, 257.0, 9.6, 2.4, 23.4, "colher", 30.0),
        food("Farofa", CARB, 406.0, 2.1, 80.3, 9.1, "colher", 15.0),
        food("Wrap integral", CARB, 300.0, 8.5, 50.0, 7.0, "unidade", 40.0),
        food(POLVILHO, OTHER, 351.0, 0.4, 86.8, 0.0),
        food(OLEO, OTHER, 884.0, 0.0, 0.0, 100.0, "colher", 8.0),
        food(CEBOLA, OTHER, 39.0, 1.7, 8.9, 0.1),
        food("Tomate", OTHER, 15.0, 1.1, 3.1, 0.2),
        food(MOLHO, OTHER, 38.0, 1.4, 7.7, 0.9),
        food("Mel", OTHER, 309.0, 0.4, 84.0, 0.0, "colher", 10.0),
        food("Pasta de amendoim", OTHER, 588.0, 25.0, 20.0, 50.0, "colher", 15.0)
    )

    /** O alimento de referência para um nome de ingrediente (lista pronta ou [extraIngredients]). */
    fun ingredient(name: String): Food? =
        (FoodExamples.all() + extraIngredients).firstOrNull { it.name == name }

    private fun food(name: String, cat: FoodCategory, kcal: Double, p: Double, c: Double, g: Double, unit: String? = null, unitGrams: Double? = null) =
        Food(name = name, category = cat, kcalPer100 = kcal, proteinPer100 = p, carbsPer100 = c, fatPer100 = g, unitLabel = unit, unitGrams = unitGrams)

    private fun i(food: String, grams: Int) = CatalogIngredient(food, grams)

    val all: List<CatalogRecipe> = listOf(
        // ---- Marmitas: carnes no molho, que voltam macias do micro-ondas.
        CatalogRecipe(
            "carne_panela", "Carne de panela de acém", PROTEIN, null, 2000, main,
            listOf(i("Acém bovino sem gordura (cozido)", 900), i(BATATA, 500), i(CENOURA, 240), i(CEBOLA, 100), i("Tomate", 120), i(OLEO, 20)),
            listOf(
                "Corte o acém em cubos grandes, tempere com sal, alho e pimenta e doure no óleo em duas levas.",
                "Junte cebola e tomate picados, refogue, cubra com água quente e cozinhe 35 min na pressão.",
                "Junte batata e cenoura em pedaços grandes e dê mais 5 min de pressão, deixando um caldo grosso."
            ),
            "Geladeira até 4 dias ou congelador. Guarde com o caldo por cima. Micro-ondas: 2 min, mexer, mais 1 min."
        ),
        CatalogRecipe(
            "frango_cremoso", "Frango cremoso com requeijão", PROTEIN, null, 2000, main,
            listOf(i(FRANGO, 1100), i(REQUEIJAO, 240), i(LEITE, 300), i(CEBOLA, 120), i(MOLHO, 160), i(OLEO, 20)),
            listOf(
                "Cozinhe o peito de frango 15 min na pressão com água, sal e alho e desfie. Guarde 1 concha do caldo.",
                "Refogue a cebola no óleo, junte o frango, o molho de tomate e o caldo.",
                "Desligue o fogo e misture o requeijão e o leite. Fica mole, mas engrossa na geladeira."
            ),
            "Geladeira até 4 dias. Combina com macarrão cozido 1 min a menos que o pacote. Micro-ondas: 1 colher de água por cima, 2 min, mexer, mais 1 min."
        ),
        CatalogRecipe(
            "escondidinho_musculo", "Escondidinho de músculo", PROTEIN, null, 2000, main,
            listOf(i(BATATA, 900), i(LEITE, 120), i(REQUEIJAO, 100), i("Músculo bovino cozido", 600), i(CEBOLA, 80), i(MOLHO, 80), i(MUCARELA, 120)),
            listOf(
                "Cozinhe o músculo 40 min na pressão com cebola, alho e sal, desfie e refogue com o molho de tomate.",
                "Amasse a batata cozida quente com o leite e o requeijão até virar purê.",
                "Monte nos potes: carne embaixo, purê em cima e muçarela. Se quiser, gratine 15 min no forno."
            ),
            "Congela muito bem. Micro-ondas: 3 min com a tampa entreaberta."
        ),
        CatalogRecipe(
            "pernil_acebolado", "Pernil desfiado acebolado", PROTEIN, null, 1500, main,
            listOf(i("Pernil suíno assado", 1050), i(CEBOLA, 300), i(OLEO, 15)),
            listOf(
                "Cozinhe o pernil em pedaços, temperado com alho, sal e limão, 45 min na pressão com 2 xícaras de água.",
                "Desfie, refogue bastante cebola em tiras e junte o pernil com o caldo do cozimento até ficar úmido."
            ),
            "Guarde com o caldo. Micro-ondas: 2 min, mexer, mais 1 min."
        ),
        CatalogRecipe(
            "picadinho_coxao", "Picadinho de coxão mole com legumes", PROTEIN, null, 2000, main,
            listOf(i("Coxão mole cozido", 1000), i(BATATA, 400), i(CENOURA, 240), i(CEBOLA, 100), i(MOLHO, 160), i(OLEO, 20)),
            listOf(
                "Corte o coxão mole em cubos pequenos e doure em levas, sem amontoar.",
                "Junte cebola, molho de tomate e água até cobrir e cozinhe 20 min na pressão.",
                "Junte batata e cenoura em cubos e dê mais 5 min de pressão, com bastante molho."
            ),
            "No molho o coxão mole não resseca. Micro-ondas: 2 min, mexer, mais 1 min."
        ),
        CatalogRecipe(
            "sobrecoxa_molho", "Sobrecoxa ao molho de tomate", PROTEIN, null, 2000, main,
            listOf(i("Sobrecoxa de frango sem pele (cozida)", 1300), i(MOLHO, 400), i(CEBOLA, 120), i(OLEO, 20)),
            listOf(
                "Tempere a sobrecoxa sem pele e sem osso com sal, alho e páprica e doure dos dois lados.",
                "Junte cebola, molho de tomate e meia xícara de água, tampe e cozinhe 25 min em fogo baixo."
            ),
            "Guarde coberta de molho. Micro-ondas: 2 min, virar, mais 1 min."
        ),
        CatalogRecipe(
            "arroz_forno_frango", "Arroz de forno com frango", PROTEIN, null, 1650, main,
            listOf(i("Arroz branco cozido", 800), i(FRANGO, 400), i(REQUEIJAO, 100), i(MUCARELA, 100), i(CENOURA, 150), i(MOLHO, 100)),
            listOf(
                "Misture o arroz cozido com o frango desfiado, a cenoura, o molho de tomate e o requeijão.",
                "Espalhe num refratário, cubra com muçarela e asse 20 min a 200 °C."
            ),
            "Geladeira até 4 dias ou congelador. Micro-ondas: 1 colher de água por cima, 2 a 3 min."
        ),
        // ---- Café da manhã e lanches que vão na marmita.
        CatalogRecipe(
            "torta_frango", "Torta de frango fit", PROTEIN, "fatia" to 180.0, 1440, morning,
            listOf(i(OVO, 200), i(LEITE, 300), i(AVEIA, 150), i(OLEO, 20), i(FRANGO, 500), i(REQUEIJAO, 150), i(CENOURA, 100), i(CEBOLA, 60), i(MOLHO, 60), i(MUCARELA, 100)),
            listOf(
                "Bata no liquidificador os ovos, o leite, a aveia, o óleo e o sal. Misture 1 colher de sopa de fermento por último.",
                "Misture o recheio: frango desfiado, requeijão, cenoura ralada, cebola refogada e molho de tomate.",
                "Numa forma de 30 × 20 cm untada, coloque metade da massa, o recheio, o resto da massa e a muçarela. Asse 35 a 40 min a 200 °C.",
                "Espere esfriar e corte em 8 fatias."
            ),
            "Geladeira até 4 dias; congele as fatias embrulhadas uma a uma. Micro-ondas: 40 a 60 s, ou coma fria."
        ),
        CatalogRecipe(
            "coxinha_fit", "Coxinha fit de batata e frango", CARB, "unidade" to 70.0, 1330, morning,
            listOf(i(BATATA, 700), i(POLVILHO, 150), i(OVO, 100), i(FRANGO, 400), i(REQUEIJAO, 120), i(CEBOLA, 40), i(AVEIA, 60)),
            listOf(
                "Amasse a batata cozida ainda quente com o polvilho, 1 ovo e sal até soltar das mãos.",
                "Misture o frango desfiado com o requeijão e a cebola refogada.",
                "Modele as coxinhas, passe no ovo batido e na aveia e asse 25 a 30 min a 200 °C, virando na metade."
            ),
            "Congela bem. Micro-ondas: 40 a 60 s (fica macia); na air fryer, 5 min a 180 °C fica crocante."
        ),
        CatalogRecipe(
            "crepioca", "Crepioca de queijo", PROTEIN, "unidade" to 160.0, 160, setOf(BREAKFAST, SNACK_PM, SUPPER),
            listOf(i(OVO, 100), i("Tapioca", 40), i(MUCARELA, 30)),
            listOf(
                "Bata 2 ovos com a goma de tapioca e uma pitada de sal.",
                "Despeje na frigideira antiaderente quente, vire quando firmar e recheie com a muçarela."
            ),
            "Melhor feita na hora. Se sobrar, geladeira até 2 dias e 30 s no micro-ondas."
        ),
        CatalogRecipe(
            "panqueca_banana", "Panqueca de banana e aveia", CARB, "unidade" to 250.0, 250, setOf(BREAKFAST, SNACK_AM, SNACK_PM),
            listOf(i(BANANA, 140), i(OVO, 100), i(AVEIA, 40)),
            listOf(
                "Amasse as bananas e misture com os ovos, a aveia e canela a gosto.",
                "Doure colheradas na frigideira antiaderente, 2 min de cada lado."
            ),
            "Geladeira até 3 dias. Micro-ondas: 30 a 40 s."
        ),
        CatalogRecipe(
            "overnight_oats", "Overnight oats de banana", CARB, "pote" to 405.0, 405, setOf(BREAKFAST, SNACK_AM, SUPPER),
            listOf(i(AVEIA, 40), i("Iogurte natural", 170), i(LEITE, 100), i(BANANA, 70), i("Pasta de amendoim", 15), i("Mel", 10)),
            listOf(
                "Num pote com tampa, misture a aveia, o iogurte e o leite.",
                "Cubra com a banana em rodelas, a pasta de amendoim e o mel e deixe a noite na geladeira."
            ),
            "Come frio. Geladeira até 3 dias; monte vários potes de uma vez."
        ),
        CatalogRecipe(
            "bolinho_frango", "Bolinho de frango de forno", PROTEIN, "unidade" to 45.0, 900, setOf(BREAKFAST, SNACK_AM, SNACK_PM),
            listOf(i(FRANGO, 500), i(BATATA, 300), i(OVO, 50), i(AVEIA, 60), i(CEBOLA, 50), i(MUCARELA, 60)),
            listOf(
                "Misture o frango desfiado, a batata amassada, o ovo, a cebola refogada e a muçarela ralada.",
                "Faça bolinhas de 45 g, passe na aveia e asse 20 min a 200 °C."
            ),
            "Congela bem. Micro-ondas: 40 s; na air fryer, 5 min."
        ),
        CatalogRecipe(
            "iogurte_proteico", "Iogurte proteico com morango e aveia", PROTEIN, "pote" to 330.0, 330, setOf(BREAKFAST, SNACK_AM, SNACK_PM, SUPPER),
            listOf(i("Iogurte natural", 170), i("Whey protein", 30), i("Morango", 100), i(AVEIA, 30)),
            listOf(
                "Misture o whey no iogurte até ficar liso.",
                "Cubra com os morangos picados e a aveia."
            ),
            "Leve num pote térmico. Geladeira até 2 dias."
        ),
        CatalogRecipe(
            "wrap_frango", "Wrap de frango com requeijão", PROTEIN, "unidade" to 220.0, 220, setOf(BREAKFAST, SNACK_PM, SUPPER),
            listOf(i("Wrap integral", 40), i(FRANGO, 100), i(REQUEIJAO, 30), i("Alface e tomate", 50)),
            listOf(
                "Espalhe o requeijão no wrap, cubra com o frango desfiado e as folhas.",
                "Enrole bem apertado e corte ao meio."
            ),
            "Monte no dia ou na véspera, enrolado em papel-alumínio. Come frio."
        ),
        CatalogRecipe(
            "omelete_forno", "Omelete de forno com legumes", PROTEIN, "pedaço" to 150.0, 900, setOf(BREAKFAST, SNACK_PM, SUPPER),
            listOf(i(OVO, 500), i(LEITE, 100), i("Abobrinha refogada", 200), i(CENOURA, 100), i(MUCARELA, 80), i(CEBOLA, 50)),
            listOf(
                "Bata 10 ovos com o leite, sal e pimenta.",
                "Junte a abobrinha, a cenoura ralada, a cebola e a muçarela, despeje numa forma untada e asse 25 min a 180 °C.",
                "Espere amornar e corte em 6 pedaços."
            ),
            "Geladeira até 4 dias. Micro-ondas: 40 s, ou coma fria."
        ),
        CatalogRecipe(
            "pao_queijo_batata", "Pão de queijo de batata", CARB, "unidade" to 25.0, 780, setOf(BREAKFAST, SNACK_AM, SNACK_PM),
            listOf(i(BATATA, 400), i(POLVILHO, 150), i(MUCARELA, 150), i(OVO, 100), i("Queijo cottage", 100)),
            listOf(
                "Amasse a batata cozida quente e misture o polvilho, os ovos, o cottage, a muçarela ralada e sal.",
                "Faça bolinhas de 25 g e asse 25 min a 200 °C."
            ),
            "Congele cru numa assadeira e depois em saco; asse direto do congelador. Micro-ondas: 20 s."
        ),
        CatalogRecipe(
            "vitamina_whey", "Vitamina de banana com whey", PROTEIN, "copo" to 500.0, 500, setOf(BREAKFAST, SNACK_PM, SUPPER),
            listOf(i(LEITE, 300), i(BANANA, 140), i("Whey protein", 30), i(AVEIA, 30)),
            listOf("Bata tudo no liquidificador com gelo."),
            "Feita na hora. Para levar, use uma garrafa térmica."
        )
    )

    fun byKey(key: String): CatalogRecipe? = all.firstOrNull { it.key == key }
}
