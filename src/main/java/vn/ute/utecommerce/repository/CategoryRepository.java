package vn.ute.utecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.ute.utecommerce.entity.CategoryEntity;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
    List<CategoryEntity> findAllByOrderByNameAsc();
    List<CategoryEntity> findAllByActiveTrueOrderByNameAsc();
    Optional<CategoryEntity> findBySlug(String slug);
}
