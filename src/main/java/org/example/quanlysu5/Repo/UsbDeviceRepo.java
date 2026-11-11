package org.example.quanlysu5.Repo;

import org.example.quanlysu5.Module.UsbDeviceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsbDeviceRepo extends JpaRepository<UsbDeviceEntity, String> {
    Optional<UsbDeviceEntity> findByDeviceId(String deviceId);
}