package org.yearup.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.yearup.models.CartItem;

import java.util.List;

@Repository
public interface ShoppingCartRepository extends JpaRepository<CartItem, Integer>
{
    List<CartItem> findByUserId(int userId);

    CartItem findByUserIdAndProductId(int userId, int productId);

    @Modifying
    @Query("delete from CartItem item where item.userId = :userId and item.productId = :productId")
    void deleteByUserIdAndProductId(@Param("userId") int userId, @Param("productId") int productId);

    void deleteByUserId(int userId);
}
