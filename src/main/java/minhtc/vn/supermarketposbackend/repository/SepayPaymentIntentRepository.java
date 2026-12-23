package minhtc.vn.supermarketposbackend.repository;

import jakarta.persistence.LockModeType;
import minhtc.vn.supermarketposbackend.entity.SepayPaymentIntent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SepayPaymentIntentRepository extends JpaRepository<SepayPaymentIntent, Long> {

    Optional<SepayPaymentIntent> findByPaymentCodeIgnoreCase(String paymentCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM SepayPaymentIntent i WHERE UPPER(i.paymentCode) = UPPER(:paymentCode)")
    Optional<SepayPaymentIntent> findByPaymentCodeForUpdate(@Param("paymentCode") String paymentCode);

    Optional<SepayPaymentIntent> findByIdempotencyKey(String idempotencyKey);

    boolean existsByPaymentCodeIgnoreCase(String paymentCode);

    boolean existsBySepayTransactionId(Long sepayTransactionId);
}
