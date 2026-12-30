package com.pln.backend.repository;

import com.pln.backend.domain.ControlePiece;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ControlePieceRepository extends JpaRepository<ControlePiece, UUID> {
    List<ControlePiece> findByPieceIdOrderByReviewedAtDesc(UUID pieceId);
}
