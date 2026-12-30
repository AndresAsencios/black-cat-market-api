package org.yearup.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.yearup.models.Order;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Integer>
{
    // Retrieve all orders belonging to a specific user
    List<Order> findByUserId(int userId);

    // Retrieve a specific order belonging to a specific user
    Optional<Order> findByOrderIdAndUserId(int orderId, int userId);
}