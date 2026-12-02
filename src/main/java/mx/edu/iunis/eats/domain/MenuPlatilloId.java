
package mx.edu.iunis.eats.domain;

import java.io.Serializable;
import java.util.Objects;

public class MenuPlatilloId implements Serializable {

    private Long idMenu;
    private Long idPlatillo;

    public MenuPlatilloId() {
    }

    public MenuPlatilloId(Long idMenu, Long idPlatillo) {
        this.idMenu = idMenu;
        this.idPlatillo = idPlatillo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MenuPlatilloId that)) return false;
        return Objects.equals(idMenu, that.idMenu)
                && Objects.equals(idPlatillo, that.idPlatillo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idMenu, idPlatillo);
    }
}
