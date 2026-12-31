package ec.com.erre.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SlugsTest {

    @Test
    void theSlugIsTheNameWithoutAccentsInLowerCaseWithDashes() {
        assertThat(Slugs.of("Sánduche de Albóndigas")).isEqualTo("sanduche-de-albondigas");
        assertThat(Slugs.of("  Lasaña  (4 porciones)! ")).isEqualTo("lasana-4-porciones");
        assertThat(Slugs.of("Piña--colada")).isEqualTo("pina-colada");
    }

    @Test
    void aNameWithoutLettersGetsADefaultSlug() {
        assertThat(Slugs.of("¡¡!!")).isEqualTo("plato");
    }

    @Test
    void theSlugIsCutWithoutEndingInADash() {
        var slug = Slugs.of("a".repeat(59) + " bcd");

        assertThat(slug).hasSizeLessThanOrEqualTo(Slugs.MAX).doesNotEndWith("-");
    }

    @Test
    void aNumberedSlugStaysWithinTheMaximum() {
        assertThat(Slugs.numbered("lasana", 2)).isEqualTo("lasana-2");
        assertThat(Slugs.numbered("a".repeat(60), 12)).hasSize(Slugs.MAX).endsWith("-12");
    }
}
