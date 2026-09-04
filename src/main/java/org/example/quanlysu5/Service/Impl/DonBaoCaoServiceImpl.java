package org.example.quanlysu5.Service.Impl;

import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.example.quanlysu5.Config.MyWebSocketHandler;
import org.example.quanlysu5.Dto.Request.*;
import org.example.quanlysu5.Dto.Response.DonBaoCao.DonBaoCaoResponse;
import org.example.quanlysu5.Enum.*;
import org.example.quanlysu5.Exception.AppException;
import org.example.quanlysu5.Exception.ErrorCode;
import org.example.quanlysu5.Form.DonBaoCaoForm;
import org.example.quanlysu5.Hepler.SecurityUtils;
import org.example.quanlysu5.Mapper.DonBaoCaoMapper;
import org.example.quanlysu5.Module.*;
import org.example.quanlysu5.Repo.DonBaoCaoRepo;
import org.example.quanlysu5.Service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class DonBaoCaoServiceImpl implements DonBaoCaoService {
    private final DonBaoCaoRepo DonBaoCaoRepo;
    DonBaoCaoMapper DonBaoCaoMapper;
    DonViService donViService;
    CaTrucService caTrucService;
    MyWebSocketHandler myWebSocketHandler;
    NhatKyService nhatKyService;
    ThongBaoService thongBaoService;
    KhungGioBaoCaoService khungGioBaoCaoService;
    SecurityUtils securityUtils;
    TaiKhoanService taiKhoanService;
    @Override
    public List<DonBaoCaoResponse> getAllDonBaoCaoToResponse() {
        return DonBaoCaoRepo.findAllByIsDeleted(false).stream()
                .map(DonBaoCaoMapper::toResponse).collect(Collectors.toList());
    }

    @Override
    public DonBaoCaoEntity getByIdDonBaoCao(String idNguoiTruc) {
        return DonBaoCaoRepo.findById(idNguoiTruc)
                .orElseThrow(() -> new AppException(ErrorCode.DONBAOCAO_NOT_FOUND));
    }

    @Override
    public DonBaoCaoResponse getByIdDonBaoCaoReponse(String idNguoiTruc) {
        return DonBaoCaoMapper.toResponse(getByIdDonBaoCao(idNguoiTruc));
    }

    @Override
    public DonBaoCaoResponse createDonBaoCaoQuanSoNgay(DonBaoCaoRequest request, String idNguoiTao) {

        DonViEntity donViEntity = donViService.getById(request.getDonVi());

        // Mặc định là báo cáo của chính đơn vị nếu không truyền loại
        LoaiDonBaoCao loai = request.getLoaiDonBaoCao() != null
                ? request.getLoaiDonBaoCao()
                : LoaiDonBaoCao.DON_VI;

        // Chỉ đơn vị cấp Trung đoàn mới được tạo báo cáo TONG_HOP
        if (loai == LoaiDonBaoCao.TONG_HOP
                && donViEntity.getCapDonVi() != CapDonVi.TRUNG_DOAN
                && donViEntity.getCapDonVi() != CapDonVi.TIEU_DOAN
                && donViEntity.getCapDonVi() != CapDonVi.SU_DOAN) {
            throw new AppException(ErrorCode.BAOCAO_TONGHOP_KHONG_HOP_LE);
        }

        DonBaoCaoEntity DonBaoCaoEntity = DonBaoCaoMapper.toEntity(request);
        CaTrucEntity caTruc = caTrucService.taoCaTrucTuDongChoNgay(
                request.getThoiGianBaoCao().toLocalDate());
        DonBaoCaoEntity.setCaTruc(caTruc);
        DonBaoCaoEntity.setCreatedAt(LocalDateTime.now());
        DonBaoCaoEntity.setIsDeleted(false);
        DonBaoCaoEntity.setNguoiTao(idNguoiTao);
        DonBaoCaoEntity.setThoiGianBaoCao(request.getThoiGianBaoCao());
        DonBaoCaoEntity.setLoaiDonBaoCao(loai);

        KhungGioBaoCaoEntity khungGio =
                khungGioBaoCaoService.getKhungGioBanNgayTheoCap(donViEntity.getCapDonVi());
        LocalTime gioBaoCao = request.getThoiGianBaoCao().toLocalTime();
        if (gioBaoCao.isBefore(khungGio.getKhunggioBatdau())
                || gioBaoCao.isAfter(khungGio.getKhunggioKetthuc())) {
            throw new AppException(ErrorCode.BAOCAO_NGOAI_KHUNG_GIO);
        }
        DonBaoCaoEntity.setStatus(Status.Nháp);
        DonBaoCaoEntity.setDonVi(donViEntity);
        DonBaoCaoEntity.setChuKySo(request.getChuKySo());
        DonBaoCaoEntity = DonBaoCaoRepo.save(DonBaoCaoEntity);
        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.CREATE)
                .doiTuongId(DonBaoCaoEntity.getIdDonBaoCao())
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername() + "Tạo thông tin đơn báo cáo mới ")
                .build());
        return DonBaoCaoMapper.toResponse(DonBaoCaoEntity);
    }
    @Override
    public List<DonBaoCaoResponse> getAllDonBaoCaoDonViConByDonVi(String idDonVi, LocalDate ngayLoc,String loaiBaoBan) {

        DonViEntity donViEntity = donViService.getById(idDonVi);

        List<DonBaoCaoEntity> donBaoCaoEntities = new ArrayList<>();

        LocalDateTime start = ngayLoc.atStartOfDay();
        LocalDateTime end = ngayLoc.atTime(23, 59, 59);

        List<DonViEntity> donviCon = donViEntity.getDonViCon();

        if (!donviCon.isEmpty()) {
            donviCon.forEach(dv -> {
                List<DonBaoCaoEntity> reports =
                        DonBaoCaoRepo.findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                                dv.getMaDonVi(),
                                start,
                                end,
                                Status.Đã_Duyệt,
                                LoaiDonBaoCao.valueOf(loaiBaoBan)
                        );

                log.warn("Đơn vị: {}, số lượng báo cáo: {}", dv.getMaDonVi(), reports.size());

                for (DonBaoCaoEntity report : reports) {
                    log.warn(
                            "ID={}, Loại={}, Trạng thái={}, Thời gian={}, Người tạo={}",
                            report.getIdDonBaoCao(),
                            report.getLoaiDonBaoCao(),
                            report.getStatus(),
                            report.getThoiGianBaoCao(),
                            report.getNguoiTao()
                    );
                }

                donBaoCaoEntities.addAll(reports);
            });
        }

        return donBaoCaoEntities.stream()
                .map(DonBaoCaoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public DonBaoCaoResponse getAllDonBaoCaoByDonVi(String idDonVi, LocalDate ngayLoc,String loaiBaoBan) {
        LocalDateTime start = ngayLoc.atStartOfDay();
        LocalDateTime end = ngayLoc.atTime(23, 59, 59);
        log.warn("ID ĐƠN VỊ: "+idDonVi);

        DonBaoCaoEntity Reports =
                DonBaoCaoRepo.findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndLoaiDonBaoCao(
                                idDonVi, start, end,LoaiDonBaoCao.valueOf(loaiBaoBan))
                        .orElseThrow(() -> new AppException(ErrorCode.DONBAOCAO_NOT_FOUND));
        return DonBaoCaoMapper.toResponse(Reports);
    }

    @Override
    public List<DonBaoCaoResponse> getAllDonBaoCaoByDonViVaKhoangThoiGian(String idDonVi, LocalDate start, LocalDate end) {

        List<DonBaoCaoEntity> donBaoCaoEntityList = DonBaoCaoRepo.findAllByDonVi_MaDonViAndThoiGianBaoCaoBetween(idDonVi, start.atStartOfDay(), end.atTime(23, 59, 59));

        return donBaoCaoEntityList.stream().map(DonBaoCaoMapper::toResponse).collect(Collectors.toList());
    }

    @Override
    public DonBaoCaoResponse getAllDonBaoCaoByDonViApprove(
            String idDonVi,
            LocalDate ngayLoc,
            String loaiBaoBan) {

        DonBaoCaoResponse donBaoCaoResponse =
                getAllDonBaoCaoByDonVi(idDonVi, ngayLoc,loaiBaoBan);

        return donBaoCaoResponse != null
                && donBaoCaoResponse.getStatus() == Status.Đã_Duyệt
                ? donBaoCaoResponse
                : null;
    }

    @Transactional
    @Override
    public DonBaoCaoResponse updateStatusApprove(String idDonBaoCao) {
        DonBaoCaoEntity donBaoCaoEntity = getByIdDonBaoCao(idDonBaoCao);
        DonViEntity donVi = donBaoCaoEntity.getDonVi();
        DonViEntity donViCha = donVi.getDonViCha();

        LocalDateTime start = donBaoCaoEntity.getThoiGianBaoCao().toLocalDate().atStartOfDay();
        LocalDateTime end   = donBaoCaoEntity.getThoiGianBaoCao().toLocalDate().atTime(23, 59, 59);

        donBaoCaoEntity.setStatus(Status.Đã_Duyệt);
        donBaoCaoEntity.setCapDuyet(donVi.getMaDonVi());
        donBaoCaoEntity.setUpdatedAt(LocalDateTime.now());
        if (donBaoCaoEntity.getLoaiDonBaoCao() == LoaiDonBaoCao.DON_VI
                && donViCha != null
                && DonBaoCaoRepo.existsByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                donViCha.getMaDonVi(), start, end,
                Status.Cần_Cập_Nhật, LoaiDonBaoCao.TONG_HOP)) {
            donBaoCaoEntity.setGhiChu("Đã sửa");
        }

        // Nếu là báo cáo đơn vị và cha đang có báo cáo TỔNG HỢP cần cập nhật -> đánh dấu đã sửa


        DonBaoCaoRepo.save(donBaoCaoEntity);

        // Đơn vị cấp cao nhất (GS003) không có cha -> gửi cho chính nó
        String maThongBao = (donViCha != null) ? donViCha.getMaDonVi() : donVi.getMaDonVi();

        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.APPROVE)
                .doiTuongId(donBaoCaoEntity.getIdDonBaoCao())
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername()
                        + " Cập nhập thông tin đơn báo cáo thành " + Status.Đã_Duyệt)
                .build());

        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo đã được duyệt\",\"message\":\"Đơn vị %s đã nộp và được duyệt báo cáo thành công\",\"type\":\"SUCCESS\"}",
                donVi.getTenDonvi());
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("SUCCESS")
                .idMuctieu(donVi.getMaDonVi())
                .noiDung("Đơn vị " + donVi.getTenDonvi() + " đã nộp và được duyệt báo cáo thành công")
                .tieuDe("Báo cáo đã được duyệt")
                .build();
        myWebSocketHandler.sendToUser(donBaoCaoEntity.getNguoiTao(), jsonMessage, thongBaoRequest);
        myWebSocketHandler.sendToDonVi(maThongBao, jsonMessage, thongBaoRequest);

        String jsonMessageDonVi = String.format(
                "{\"title\":\"Đã duyệt báo cáo\",\"message\":\"Báo cáo của đơn vị %s đã được phê duyệt và hoàn tất xử lý\",\"type\":\"SUCCESS\"}",
                donVi.getTenDonvi());
        ThongBaoRequest thongBaoDonVi = ThongBaoRequest.builder()
                .loaiThongBao("SUCCESS")
                .idMuctieu(maThongBao)
                .tieuDe("Đã duyệt báo cáo")
                .noiDung("Báo cáo của đơn vị " + donVi.getTenDonvi() + " đã được phê duyệt và hoàn tất xử lý")
                .build();
        myWebSocketHandler.sendToDonVi(maThongBao, jsonMessageDonVi, thongBaoDonVi);

        ThongBaoRequest thongBaoRefure = ThongBaoRequest.builder()
                .loaiThongBao("SUCCESS")
                .idMuctieu(donBaoCaoEntity.getNguoiTao())
                .noiDung("Báo cáo ngày " + LocalDate.now() + " đã được duyệt")
                .tieuDe("Báo cáo đã được duyệt")
                .build();
        thongBaoService.createThongBaoTaiKhoan(thongBaoRefure);

        return DonBaoCaoMapper.toResponse(donBaoCaoEntity);
    }

    @Override
    public DonBaoCaoResponse updateStatusWaitingApprove(String idDonBaoCao) {
        DonBaoCaoEntity donBaoCaoEntity = getByIdDonBaoCao(idDonBaoCao);
        DonViEntity donViCha = donBaoCaoEntity.getDonVi().getDonViCha();

        LocalDateTime start = donBaoCaoEntity.getThoiGianBaoCao().toLocalDate().atStartOfDay();
        LocalDateTime end   = donBaoCaoEntity.getThoiGianBaoCao().toLocalDate().atTime(23, 59, 59);
        if (donBaoCaoEntity.getLoaiDonBaoCao()==LoaiDonBaoCao.TONG_HOP) {
            nhatKyService.createNhatKy(NhatKyRequest.builder()
                    .doiTuong(DoiTuongNhatKy.BAO_CAO)
                    .hanhDong(HanhDongNhatKy.UPDATE)
                    .doiTuongId(donBaoCaoEntity.getIdDonBaoCao())
                    .taiKhoan(SecurityUtils.getClaim("sub"))
                    .trangThai(TrangThaiNhatKy.THANH_CONG)
                    .moTa("Tài khoản " + SecurityUtils.getUsername() + " Cập nhập thông tin đơn báo cáo thành "+Status.Chờ_Duyệt)
                    .build());
            donBaoCaoEntity.setStatus(Status.Chờ_Duyệt);
        } else {
            nhatKyService.createNhatKy(NhatKyRequest.builder()
                    .doiTuong(DoiTuongNhatKy.BAO_CAO)
                    .hanhDong(HanhDongNhatKy.APPROVE)
                    .doiTuongId(donBaoCaoEntity.getIdDonBaoCao())
                    .taiKhoan(SecurityUtils.getClaim("sub"))
                    .trangThai(TrangThaiNhatKy.THANH_CONG)
                    .moTa("Tài khoản " + SecurityUtils.getUsername() + " Cập nhập thông tin đơn báo cáo thành "+Status.Đã_Duyệt)
                    .build());
            if (donBaoCaoEntity.getLoaiDonBaoCao() == LoaiDonBaoCao.DON_VI
                    && donViCha != null
                    && DonBaoCaoRepo.existsByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                    donViCha.getMaDonVi(), start, end,
                    Status.Cần_Cập_Nhật, LoaiDonBaoCao.TONG_HOP)) {
                donBaoCaoEntity.setGhiChu("Đã sửa");
            }
            donBaoCaoEntity.setStatus(Status.Đã_Duyệt);
        }
        donBaoCaoEntity.setUpdatedAt(LocalDateTime.now());
        DonBaoCaoRepo.save(donBaoCaoEntity);
        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo đã nộp\",\"message\":\"Đơn vị %s đã nộp báo cáo\",\"type\":\"SUCCESS\"}",
                donBaoCaoEntity.getDonVi().getTenDonvi()
        );
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("SUCCESS")
                .idMuctieu(donBaoCaoEntity.getDonVi().getMaDonVi())
                .noiDung("Đơn vị " + donBaoCaoEntity.getDonVi().getTenDonvi() + " đã nộp báo cao")
                .tieuDe("Báo cáo đã nộp")
                .build();
        myWebSocketHandler.sendToDonVi(donBaoCaoEntity.getDonVi().getMaDonVi(), jsonMessage, thongBaoRequest);
        return DonBaoCaoMapper.toResponse(donBaoCaoEntity);
    }

    @Override
    public DonBaoCaoResponse updateStatusWaitingDraf(String idDonBaoCao) {
        DonBaoCaoEntity donBaoCaoEntity = getByIdDonBaoCao(idDonBaoCao);
        donBaoCaoEntity.setStatus(Status.Nháp);
        donBaoCaoEntity.setUpdatedAt(LocalDateTime.now());
        DonBaoCaoRepo.save(donBaoCaoEntity);
        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.UPDATE)
                .doiTuongId(donBaoCaoEntity.getIdDonBaoCao())
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername() + " Cập nhập thông tin đơn báo cáo thành "+Status.Nháp)
                .build());
        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo đã bị thu hồi\",\"message\":\"Báo cáo của đơn vị %s đã được thu hồi và không còn chờ phê duyệt\",\"type\":\"WARNING\"}",
                donBaoCaoEntity.getDonVi().getTenDonvi()
        );
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("WARNING")
                .idMuctieu(donBaoCaoEntity.getNguoiTao())
                .tieuDe("Báo cáo đã bị thu hồi")
                .noiDung(
                        "Báo cáo của đơn vị "
                                + donBaoCaoEntity.getDonVi().getTenDonvi()
                                + " đã được thu hồi. Vui lòng kiểm tra, chỉnh sửa và nộp lại khi cần."
                )
                .build();
        myWebSocketHandler.sendToDonVi(donBaoCaoEntity.getDonVi().getMaDonVi(), jsonMessage, thongBaoRequest);

        return DonBaoCaoMapper.toResponse(donBaoCaoEntity);
    }

    @Override
    public DonBaoCaoResponse updateStatusRefuse(String idDonBaoCao, GhiChuRequest ghiChuRequest) {
        DonBaoCaoEntity donBaoCaoEntity = getByIdDonBaoCao(idDonBaoCao);
        donBaoCaoEntity.setGhiChu(ghiChuRequest.getGhiChu());
        donBaoCaoEntity.setStatus(Status.Từ_Chối);
        donBaoCaoEntity.setUpdatedAt(LocalDateTime.now());
        DonViEntity donVi = donBaoCaoEntity.getDonVi();

        String maThongBao =
                "GS003".equals(donVi.getMaDonVi())
                        ? donVi.getMaDonVi()
                        : donVi.getDonViCha().getMaDonVi();
        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.REJECT)
                .doiTuongId(donBaoCaoEntity.getIdDonBaoCao())
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername() + " Cập nhập thông tin đơn báo cáo thành "+Status.Từ_Chối)
                .build());
        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo bị từ chối\",\"message\":\"Báo cáo của đơn vị %s đã bị từ chối. Vui lòng kiểm tra ghi chú và chỉnh sửa.\",\"type\":\"WARNING\"}",
                donBaoCaoEntity.getDonVi().getTenDonvi()
        );
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("WARNING")
                .idMuctieu(maThongBao)
                .tieuDe("Báo cáo bị từ chối")
                .noiDung(
                        "Báo cáo của đơn vị "
                                + donBaoCaoEntity.getDonVi().getTenDonvi()
                                + " đã bị từ chối. Vui lòng xem ghi chú để bổ sung hoặc chỉnh sửa."
                )
                .build();
        myWebSocketHandler.sendToUser(donBaoCaoEntity.getNguoiTao(), jsonMessage, thongBaoRequest);
        ThongBaoRequest thongBaoRefure = ThongBaoRequest.builder()
                .loaiThongBao("WARN")
                .idMuctieu(donBaoCaoEntity.getNguoiTao())
                .noiDung("Báo cáo ngày " + LocalDate.now() + " đã bị từ chối và được trả lại")
                .tieuDe("Báo cáo đã từ chối")
                .build();
        thongBaoService.createThongBaoTaiKhoan(thongBaoRefure);

        DonBaoCaoRepo.save(donBaoCaoEntity);
        return DonBaoCaoMapper.toResponse(donBaoCaoEntity);
    }

    @Transactional
    @Override
    public DonBaoCaoResponse updateDonBaoCao(String idDonBaoCao, DonBaoCaoForm update) {
        DonBaoCaoEntity donBaoCao = DonBaoCaoRepo.findById(idDonBaoCao)
                .orElseThrow(() -> {
                    ghiNhatKyThatBai(idDonBaoCao);   // tách ra, ghi ở transaction riêng
                    return new AppException(ErrorCode.DONBAOCAO_NOT_FOUND);
                });

        // Xác định trạng thái mới rõ ràng
        if (donBaoCao.getStatus() == Status.Chờ_Duyệt) {
            donBaoCao.setGhiChu("");
            // giữ nguyên Chờ_Duyệt
        } else {
            if (donBaoCao.getStatus() == Status.Từ_Chối) {
                donBaoCao.setGhiChu("Đã sửa");
            }
            donBaoCao.setStatus(Status.Nháp);
        }

        // Map phần còn lại; nhờ IGNORE nên field null trong form không xoá dữ liệu cũ
        DonBaoCaoMapper.update(donBaoCao, update);
        donBaoCao.setUpdatedAt(LocalDateTime.now());
        DonBaoCaoRepo.save(donBaoCao);

        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.UPDATE)
                .doiTuongId(donBaoCao.getIdDonBaoCao())
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername()
                        + " cập nhật đơn báo cáo thành " + donBaoCao.getStatus())
                .build());

        return DonBaoCaoMapper.toResponse(donBaoCao);
    }
    @Override
    public void deleteDonBaoCao(String idDonBaoCao) {
        DonBaoCaoEntity DonBaoCao = DonBaoCaoRepo.findById(idDonBaoCao)
                .orElseThrow(() -> {
                    nhatKyService.createNhatKy(NhatKyRequest.builder()
                            .doiTuong(DoiTuongNhatKy.BAO_CAO)
                            .hanhDong(HanhDongNhatKy.UPDATE)
                            .doiTuongId(idDonBaoCao)
                            .taiKhoan(SecurityUtils.getClaim("sub"))
                            .trangThai(TrangThaiNhatKy.THAT_BAI)
                            .moTa("Tài khoản " + SecurityUtils.getUsername() + " không cập nhập thông tin đơn báo cáo do "+ErrorCode.DONBAOCAO_NOT_FOUND)
                            .build());
                    return new AppException(ErrorCode.DONBAOCAO_NOT_FOUND);
                });
        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.DELETE)
                .doiTuongId(idDonBaoCao)
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THANH_CONG)
                .moTa("Tài khoản " + SecurityUtils.getUsername() + "xóa thông tin đơn báo cáo")
                .build());
        DonBaoCaoRepo.deleteById(idDonBaoCao);
    }
    @Transactional
    @Override
    public DonBaoCaoResponse traBaoCao(TraBaoCaoRequest request) {

        TaikhoanEntity taikhoan= taiKhoanService.getTaiKhoanById(SecurityUtils.getClaim("sub"));
        DonViEntity DonViCha=taikhoan.getDonVi();
        DonBaoCaoEntity tongHop =
                DonBaoCaoRepo.findById(request.getIdDonBaoCao())
                        .orElseThrow(() ->
                                new AppException(
                                        ErrorCode.DONBAOCAO_NOT_FOUND
                                ));
        if(DonViCha.getMaDonVi().equals(tongHop.getDonVi().getMaDonVi())){
            throw new AppException(ErrorCode.KHONG_CO_QUYEN_TRA_BAOCAO);
        }


        tongHop.setStatus(Status.Cần_Cập_Nhật);
        tongHop.setGhiChu(request.getGhiChu());
        tongHop.setUpdatedAt(LocalDateTime.now());
        tongHop.setChuKySo(null);

        DonBaoCaoRepo.save(tongHop);
        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo bị trả về\",\"message\":\"Báo cáo của đơn vị %s đã bị trả về. Vui lòng kiểm tra ghi chú và chỉnh sửa.\",\"type\":\"WARNING\"}",
                tongHop.getDonVi().getMaDonVi()
        );
        log.warn(tongHop.getDonVi().getMaDonVi());
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("WARNING")
                .idMuctieu(tongHop.getDonVi().getMaDonVi())
                .tieuDe("Báo cáo bị trả về")
                .noiDung(
                        "Báo cáo của đơn vị "
                                + tongHop.getDonVi().getMaDonVi()
                                + " đã bị trả về. Vui lòng xem ghi chú để bổ sung hoặc chỉnh sửa."
                )
                .build();
        myWebSocketHandler.sendToDonVi(tongHop.getDonVi().getMaDonVi(), jsonMessage, thongBaoRequest);
        thongBaoService.createThongBaoTaiKhoan(thongBaoRequest);

        return DonBaoCaoMapper.toResponse(tongHop);
    }

    @Transactional
    @Override
    public DonBaoCaoResponse returnRepostTongHopToDraft(
            DonBaoCaoForm update,
            String maDonVi,
            LocalDate ngayBaoCao    ){
        LocalDateTime start = ngayBaoCao.atStartOfDay();
        LocalDateTime end = ngayBaoCao.atTime(23, 59, 59);
        DonBaoCaoEntity report =
                DonBaoCaoRepo
                        .findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                                maDonVi,
                                start,
                                end,
                                Status.Cần_Cập_Nhật,
                                LoaiDonBaoCao.TONG_HOP
                        )
                        .stream()
                        .findFirst()
                        .orElseThrow(() ->
                                new AppException(
                                        ErrorCode.DONBAOCAO_NOT_FOUND
                                ));
        if (report.getLoaiDonBaoCao() != LoaiDonBaoCao.TONG_HOP) {
            throw new AppException(ErrorCode.INVALID_REPORT_TYPE);
        }

        if (report.getStatus() != Status.Cần_Cập_Nhật) {
            throw new AppException(ErrorCode.INVALID_REPORT_STATUS);
        }
        DonBaoCaoMapper.update(report,update);
        report.setGhiChu("Đã sửa");
        report.setStatus(Status.Nháp);
        report.setUpdatedAt(LocalDateTime.now());

        DonBaoCaoRepo.save(report);
        String jsonMessage = String.format(
                "{\"title\":\"Báo cáo bị trả về\",\"message\":\"Báo cáo của đơn vị %s đã bị trả về. Vui lòng kiểm tra ghi chú và chỉnh sửa.\",\"type\":\"WARNING\"}",
                report.getDonVi().getMaDonVi()
        );
        ThongBaoRequest thongBaoRequest = ThongBaoRequest.builder()
                .loaiThongBao("WARNING")
                .idMuctieu(report.getDonVi().getMaDonVi())
                .tieuDe("Báo cáo bị trả về")
                .noiDung(
                        "Báo cáo của đơn vị "
                                + report.getDonVi().getMaDonVi()
                                + " đã bị trả về. Vui lòng xem ghi chú để bổ sung hoặc chỉnh sửa."
                )
                .build();
        myWebSocketHandler.sendToDonVi(report.getDonVi().getMaDonVi(), jsonMessage, thongBaoRequest);
        thongBaoService.createThongBaoTaiKhoan(thongBaoRequest);
        return DonBaoCaoMapper.toResponse(report);
    }

    @Transactional
    @Override
    public DonBaoCaoResponse returnReportToDraft(
            String maDonVi,
            LocalDate ngayBaoCao,
            String lyDo
    ) {
        LocalDateTime start = ngayBaoCao.atStartOfDay();
        LocalDateTime end   = ngayBaoCao.atTime(23, 59, 59);

        DonViEntity donVi = donViService.getById(maDonVi);
        DonViEntity donViCha = donVi.getDonViCha();
        if (donViCha == null) {
            throw new AppException(ErrorCode.DONVI_NOT_FOUND);
        }
        String maCha = donViCha.getMaDonVi();

        // 1) Không cho trả về nếu tổng hợp của cha ĐÃ DUYỆT (đã chốt sổ)
        boolean tongHopChaDaDuyet = DonBaoCaoRepo
                .findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                        maCha, start, end, Status.Đã_Duyệt, LoaiDonBaoCao.TONG_HOP)
                .stream().findFirst().isPresent();
        if (tongHopChaDaDuyet) {
            throw new AppException(ErrorCode.INVALID_DONBAOCAO);
        }

        // 2) Lấy báo cáo DON_VI đã duyệt của chính đơn vị (query đã lọc sẵn status + loại)
        DonBaoCaoEntity report = DonBaoCaoRepo
                .findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                        maDonVi, start, end, Status.Đã_Duyệt, LoaiDonBaoCao.DON_VI)
                .stream().findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.DONBAOCAO_NOT_FOUND));

        // 3) Nếu tổng hợp cha đang Từ_Chối thì mở về Cần_Cập_Nhật
        DonBaoCaoRepo
                .findByDonVi_MaDonViAndThoiGianBaoCaoBetweenAndStatusAndLoaiDonBaoCao(
                        maCha, start, end, Status.Từ_Chối, LoaiDonBaoCao.TONG_HOP)
                .stream().findFirst()
                .ifPresent(th -> {
                    th.setStatus(Status.Cần_Cập_Nhật);
                    DonBaoCaoRepo.save(th);
                });

        // 4) Trả báo cáo con về Nháp
        report.setStatus(Status.Nháp);
        report.setGhiChu(lyDo);
        report.setChuKySo(null);
        report.setUpdatedAt(LocalDateTime.now());
        DonBaoCaoRepo.save(report);

        nhatKyService.createNhatKy(
                NhatKyRequest.builder()
                        .doiTuong(DoiTuongNhatKy.BAO_CAO)
                        .hanhDong(HanhDongNhatKy.UPDATE)
                        .doiTuongId(report.getIdDonBaoCao())
                        .taiKhoan(SecurityUtils.getClaim("sub"))
                        .trangThai(TrangThaiNhatKy.THANH_CONG)
                        .moTa("Báo cáo đơn vị " + report.getDonVi().getTenDonvi()
                                + " bị trả về Nháp. Lý do: " + lyDo)
                        .build()
        );
        return DonBaoCaoMapper.toResponse(report);
    }
    @Transactional()
    public void ghiNhatKyThatBai(String idDonBaoCao) {
        nhatKyService.createNhatKy(NhatKyRequest.builder()
                .doiTuong(DoiTuongNhatKy.BAO_CAO)
                .hanhDong(HanhDongNhatKy.UPDATE)
                .doiTuongId(idDonBaoCao)
                .taiKhoan(SecurityUtils.getClaim("sub"))
                .trangThai(TrangThaiNhatKy.THAT_BAI)
                .moTa("Tài khoản " + SecurityUtils.getUsername()
                        + " cập nhật đơn báo cáo thất bại: " + ErrorCode.DONBAOCAO_NOT_FOUND)
                .build());
    }
}
