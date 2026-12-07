package mx.edu.iunis.eats.domain;

import java.io.Serializable;
import java.util.Objects;

public class MenuComboId implements Serializable {

    private Long idMenu;
    private Long idCombo;

    public MenuComboId() {
    }

    public MenuComboId(Long idMenu, Long idCombo) {
        this.idMenu = idMenu;
        this.idCombo = idCombo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MenuComboId that)) return false;
        return Objects.equals(idMenu, that.idMenu)
                && Objects.equals(idCombo, that.idCombo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idMenu, idCombo);
    }
}