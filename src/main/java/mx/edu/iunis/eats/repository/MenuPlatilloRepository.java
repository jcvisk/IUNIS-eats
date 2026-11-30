package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.MenuPlatillo;
import mx.edu.iunis.eats.domain.MenuPlatilloId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MenuPlatilloRepository
        extends JpaRepository<MenuPlatillo, MenuPlatilloId> {
    List<MenuPlatillo> findByIdMenu(Long idMenu);

    void deleteByIdMenu(Long idMenu);
}
