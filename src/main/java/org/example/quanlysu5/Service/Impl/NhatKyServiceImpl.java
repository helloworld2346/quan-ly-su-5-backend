package org.example.quanlysu5.Service.Impl;

import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.example.quanlysu5.Dto.Request.NhatKyRequest;
import org.example.quanlysu5.Dto.Request.TimKiemNhatKyRequest;
import org.example.quanlysu5.Dto.Response.NhatKy.NhatKyResponse;
import org.example.quanlysu5.Exception.AppException;
import org.example.quanlysu5.Exception.ErrorCode;
import org.example.quanlysu5.Hepler.SecurityUtils;
import org.example.quanlysu5.Mapper.NhatKyMapper;
import org.example.quanlysu5.Module.NhatKyEntity;
import org.example.quanlysu5.Module.TaikhoanEntity;
import org.example.quanlysu5.Repo.NhatKyRepo;
import org.example.quanlysu5.Repo.TaiKhoanRepo;
import org.example.quanlysu5.Service.Impl.Specification.NhatKySpecification;
import org.example.quanlysu5.Service.NhatKyService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class NhatKyServiceImpl implements NhatKyService {
    private final NhatKyRepo nhatKyRepo;
    NhatKyMapper nhatKyMapper;
    TaiKhoanRepo taiKhoanRepo;
    @Override
    public NhatKyResponse createNhatKy(NhatKyRequest entity) {
        NhatKyEntity nhatKy = nhatKyMapper.toEntity(entity);

        TaikhoanEntity taikhoanEntity = taiKhoanRepo.findById(entity.getTaiKhoan())
                .orElseThrow(() -> new AppException(ErrorCode.ACCOUNT_NOT_FOUND));
        nhatKy.setTaiKhoan(taikhoanEntity);

        // Điền thông tin request nếu chưa có (null khi gọi từ scheduler)
        if (nhatKy.getHttpMethod() == null) {
            nhatKy.setHttpMethod(SecurityUtils.getCurrentHttpMethod());
        }
        if (nhatKy.getUri() == null) {
            nhatKy.setUri(SecurityUtils.getCurrentUri());
        }
        if (nhatKy.getIpAddress() == null) {
            nhatKy.setIpAddress(SecurityUtils.getCurrentIp());
        }
        if (nhatKy.getMacAddress() == null) {
            nhatKy.setMacAddress(SecurityUtils.getCurrentMac());
        }

        nhatKy.setCreatedAt(LocalDateTime.now());
        nhatKy.setIsDeleted(false);
        nhatKyRepo.save(nhatKy);
        return nhatKyMapper.toResponse(nhatKy);
    }


    @Override
    public Page<NhatKyResponse> search(TimKiemNhatKyRequest request, Pageable pageable) {
        Specification<NhatKyEntity> specification = Specification
                .where(NhatKySpecification.hasTaiKhoanId(request.getTaiKhoan()))
                .and(NhatKySpecification.hasHanhDong(request.getHanhDong()))
                .and(NhatKySpecification.hasDoiTuong(request.getDoiTuong()))
                .and(NhatKySpecification.hasTrangThai(request.getTrangThai()))
                .and(NhatKySpecification.hasMoTa(request.getMoTa()))
                .and(
                        NhatKySpecification.createdFrom(
                                request.getTuNgay() == null
                                        ? null
                                        : request.getTuNgay()
                        )
                )
                .and(
                        NhatKySpecification.createdTo(
                                request.getDenNgay() == null
                                        ? null
                                        : request.getDenNgay()
                        )
                );
        return nhatKyRepo.findAll(specification, pageable).map(nhatKyMapper::toResponse);
    }
    private String currentIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest req = attrs.getRequest();
            String ip = req.getHeader("X-Forwarded-For");
            return (ip == null || ip.isBlank()) ? req.getRemoteAddr() : ip.split(",")[0];
        } catch (Exception e) {
            return null;
        }
    }


    @Override
    public NhatKyEntity getById(String idNhatKy) {
        return nhatKyRepo.findById(idNhatKy)
                .orElseThrow(()->new AppException(ErrorCode.NHATKY_NOT_FOUND));
    }

    @Override
    public NhatKyResponse getByIdResposne(String idNhatKy) {
        return nhatKyMapper.toResponse(getById(idNhatKy));
    }

    @Override
    public void deleteNhatKy(String idNhatKy) {
        NhatKyEntity nhatKy=getById(idNhatKy);
        nhatKyRepo.deleteById(nhatKy.getIdNhatKy());
    }
}
