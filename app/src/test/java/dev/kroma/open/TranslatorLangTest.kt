package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Test

class TranslatorLangTest {
    private fun auto(s: String) = Translator.lang(s)

    @Test fun readsAsItsLanguage() {
        assertEquals("fr", auto("une fille aux cheveux argentés, yeux rouges, robe blanche, debout dans un champ de fleurs"))
        assertEquals("fr", auto("1girl, solo, cheveux longs, uniforme scolaire, assise près de la fenêtre"))
        assertEquals("de", auto("Ein alter Leuchtturm im Sturm, hohe Wellen schlagen gegen die Felsen, Ölgemälde"))
        assertEquals("de", auto("1girl, solo, lange Haare, Schuluniform, sitzt am Fenster"))
        assertEquals("es", auto("una chica con pelo plateado, ojos rojos, vestido blanco"))
        assertEquals("ko", auto("은발 소녀, 붉은 눈")); assertEquals("ru", auto("девушка, solo"))
    }
    /** English is left alone, names and loan words in it too; Portuguese is not taken for Spanish */
    @Test fun leavesTheRest() {
        for (s in listOf("1girl, solo, silver hair, red eyes, white dress, flower field, masterpiece", "a red fox in the snow, cinematic lighting, 35mm photo",
            "a cozy café in Los Angeles at night, neon sign", "blue robe, die-cut sticker, chat bubble, on the table", "Las Vegas skyline, art déco poster", "Pokémon trainer, jalapeño on a plate",
            "uma garota de cabelos prateados, olhos vermelhos, vestido branco, em pé em um campo de flores", "um gato preto sobre o telhado, noite, céu com estrelas", "")) assertEquals(s, null, auto(s))
    }
    /** asked for with the app in French: a prompt with too few signs is taken for French, one in Portuguese or an app in English is not */
    @Test fun asked() {
        assertEquals("fr", Translator.lang("chat roux dormant", "fr")); assertEquals(null, Translator.lang("chat roux dormant", "en")); assertEquals(null, Translator.lang("uma garota com vestido", "es"))
        assertEquals("ja", Translator.lang("猫の絵、かわいい", "fr"))
    }
}
