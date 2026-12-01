package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.MenuCombo;
import mx.edu.iunis.eats.domain.MenuComboId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MenuComboRepository
        extends JpaRepository<MenuCombo, MenuComboId> {

    List<MenuCombo> findByIdMenu(Long idMenu);

    void deleteByIdMenu(Long idMenu);

}