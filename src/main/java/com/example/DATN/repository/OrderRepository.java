package com.example.DATN.repository;

import com.example.DATN.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Integer> {
    List<Order> findByUser_UserID(Integer userId);
    List<Order> findByUser_UserIDOrderByOrderDateDesc(Integer userId);

    @Query("SELECT o FROM Order o WHERE o.user.userID = :userId OR o.orderedByUser.userID = :userId ORDER BY o.orderDate DESC")
    List<Order> findOrdersForCustomerOrBehalf(@Param("userId") Integer userId);

    @Query("SELECT o FROM Order o " +
           "WHERE (o.status <> 'PENDING_CONFIRMATION' OR o.checkoutConfirmed IS NULL OR o.checkoutConfirmed = true) " +
           "ORDER BY " +
           "CASE WHEN o.status = 'PENDING_CONFIRMATION' THEN 1 " +
           "     WHEN o.status = 'PENDING' THEN 2 " +
           "     WHEN o.status = 'SHIPPING' THEN 3 " +
           "     WHEN o.status = 'COMPLETED' THEN 4 " +
           "     ELSE 5 END ASC, " +
           "o.orderDate DESC")
    List<Order> findAllPrioritized();

    List<Order> findByStatusOrderByOrderDateDesc(String status);

    @Query("SELECT COUNT(o) FROM Order o " +
           "WHERE o.status = :status " +
           "AND (o.status <> 'PENDING_CONFIRMATION' OR o.checkoutConfirmed IS NULL OR o.checkoutConfirmed = true)")
    long countByStatus(@Param("status") String status);

    @Query("SELECT COUNT(o) FROM Order o " +
           "WHERE o.assignedStaff.userID = :staffId AND o.status IN :statuses " +
           "AND (o.status <> 'PENDING_CONFIRMATION' OR o.checkoutConfirmed IS NULL OR o.checkoutConfirmed = true)")
    long countByAssignedStaff_UserIDAndStatusIn(@Param("staffId") Integer staffId, @Param("statuses") List<String> statuses);

    @Query("SELECT o FROM Order o WHERE (o.user.userID = :userId OR o.orderedByUser.userID = :userId) " +
           "AND o.status = 'COMPLETED' " +
           "AND (o.deliveryConfirmationStatus IS NULL OR o.deliveryConfirmationStatus = 'PENDING_CONFIRM') " +
           "ORDER BY o.orderDate DESC")
    List<Order> findCompletedAwaitingCustomerConfirmation(@Param("userId") Integer userId);

    @Query("SELECT o FROM Order o WHERE o.status = 'PENDING_CONFIRMATION' AND o.checkoutConfirmed = false")
    List<Order> findUnconfirmedCheckoutOrders();

    @Query("SELECT o FROM Order o WHERE (o.user.userID = :userId OR o.orderedByUser.userID = :userId) " +
           "AND o.status = 'PENDING_CONFIRMATION' AND o.checkoutConfirmed = false")
    List<Order> findUnconfirmedCheckoutOrdersForUser(@Param("userId") Integer userId);
}
