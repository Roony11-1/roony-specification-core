package io.github.roony11_1.specification.core.internal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FieldAccessTest
{
    static class Bean
    {
        private boolean active = true;
        private String label = "original";

        transient String cached = "transient";

        public boolean isActive()
        {
            return active;
        }

        // 'isX' con retorno no booleano NO es getter
        public String isLabel()
        {
            return label;
        }
    }

    @Test
    void isBooleanoResuelveComoGetter()
    {
        assertThat(FieldAccess.resolve(Bean.class, "active"))
            .isPresent()
            .get()
            .satisfies(access -> {
                assertThat(access.type()).isEqualTo(boolean.class);
                assertThat(access.read(new Bean())).isEqualTo(true);
            });
    }

    @Test
    void isNoBooleanoNoResuelveComoGetterPeroSiElCampo()
    {
        // sin campo 'label' detectable por getter isLabel(String): cae al campo privado
        assertThat(FieldAccess.resolve(Bean.class, "label"))
            .isPresent()
            .get()
            .satisfies(access -> assertThat(access.type()).isEqualTo(String.class));
    }

    @Test
    void campoTransientNoEsLegible()
    {
        assertThat(FieldAccess.resolve(Bean.class, "cached")).isEmpty();
    }

    @Test
    void jerarquiaExcluyeObjectYEsInmutable()
    {
        assertThat(FieldAccess.hierarchy(Bean.class))
            .startsWith(Bean.class)
            .doesNotContain(Object.class);
        assertThat(FieldAccess.hierarchy(Bean.class))
            .isSameAs(FieldAccess.hierarchy(Bean.class));
        org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> FieldAccess.hierarchy(Bean.class).add(Object.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
