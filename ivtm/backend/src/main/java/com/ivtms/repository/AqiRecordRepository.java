package com.ivtms.repository;

import com.ivtms.entity.AqiRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AqiRecordRepository extends JpaRepository<AqiRecord, Long> {
    List<AqiRecord> findByRegionContainingIgnoreCase(String region);
}
