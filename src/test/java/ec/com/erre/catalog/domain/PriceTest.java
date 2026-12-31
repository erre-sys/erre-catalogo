package ec.com.erre.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PriceTest {

    @Test
    void theBaseAndTheVatAddUpToThePrice() {
        var price = new Price(new BigDecimal("4.5"), VatRate.STANDARD);

        assertThat(price.amount()).isEqualByComparingTo("4.50");
        assertThat(price.amount().scale()).isEqualTo(2);
        assertThat(price.base()).isEqualByComparingTo("3.91");
        assertThat(price.vat()).isEqualByComparingTo("0.59");
        assertThat(price.base().add(price.vat())).isEqualByComparingTo(price.amount());
    }

    @Test
    void withoutVatTheBaseIsThePrice() {
        var price = new Price(new BigDecimal("3"), VatRate.ZERO);

        assertThat(price.base()).isEqualByComparingTo("3.00");
        assertThat(price.vat()).isEqualByComparingTo("0.00");
    }

    @Test
    void aPriceIsMoreThanZeroUpToAThousandWithTwoDecimals() {
        assertThat(Price.isValid(new BigDecimal("0.01"))).isTrue();
        assertThat(Price.isValid(new BigDecimal("1000"))).isTrue();
        assertThat(Price.isValid(new BigDecimal("4.50000"))).isTrue();
        assertThat(Price.isValid(BigDecimal.ZERO)).isFalse();
        assertThat(Price.isValid(new BigDecimal("-1"))).isFalse();
        assertThat(Price.isValid(new BigDecimal("1000.01"))).isFalse();
        assertThat(Price.isValid(new BigDecimal("4.555"))).isFalse();
        assertThatThrownBy(() -> new Price(BigDecimal.ZERO, VatRate.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyTheKnownVatRatesExist() {
        assertThat(VatRate.of(15)).isEqualTo(VatRate.STANDARD);
        assertThat(VatRate.of(0)).isEqualTo(VatRate.ZERO);
        assertThatThrownBy(() -> VatRate.of(12)).isInstanceOf(IllegalArgumentException.class);
    }
}
