package org.example.quanlysu5.Repo;

import org.example.quanlysu5.Module.CaTrucEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CaTrucRepo extends JpaRepository<CaTrucEntity, String>, JpaSpecificationExecutor<CaTrucEntity> {

    // Ưu tiên 1: @EntityGraph fix N+1 — load trucChiHuy và trucBanTacChien trong 1 JOIN query
    @EntityGraph(attributePaths = {"trucChiHuy", "trucBanTacChien"})
    List<CaTrucEntity> findAllByIsDeleted(boolean isDeleted);

    @EntityGraph(attributePaths = {"trucChiHuy", "trucBanTacChien"})
    @Query("SELECT c FROM CaTrucEntity c WHERE c.isDeleted = false AND c.ngaytruc BETWEEN :tuNgay AND :denNgay ORDER BY c.ngaytruc DESC")
    List<CaTrucEntity> findByNgaytrucBetweenAndIsDeletedFalse(
            @Param("tuNgay") LocalDate tuNgay,
            @Param("denNgay") LocalDate denNgay
    );

    Optional<CaTrucEntity> findByNgaytruc(LocalDate ngaytruc);
    boolean existsByNgaytruc(LocalDate ngaytruc);

    @Query("SELECT c FROM CaTrucEntity c WHERE c.trucChiHuy IS NOT NULL AND c.ngaytruc >= :today ORDER BY c.ngaytruc ASC")
    List<CaTrucEntity> findCaTrucChiHuy(@Param("today") LocalDate today);

    @Query("SELECT c FROM CaTrucEntity c WHERE c.trucBanTacChien IS NOT NULL AND c.ngaytruc >= :today ORDER BY c.ngaytruc ASC")
    List<CaTrucEntity> findCaTrucTacChien(@Param("today") LocalDate today);
}