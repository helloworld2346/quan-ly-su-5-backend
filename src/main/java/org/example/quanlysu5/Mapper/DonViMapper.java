package org.example.quanlysu5.Mapper;

import org.example.quanlysu5.Dto.Request.DonviRequest;
import org.example.quanlysu5.Dto.Response.DonVi.DonViResponse;
import org.example.quanlysu5.Enum.CapDonVi;
import org.example.quanlysu5.Form.DonviForm;
import org.example.quanlysu5.Module.DonViEntity;
import org.mapstruct.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
@Mapper(componentModel = "spring")
public interface DonViMapper {

    @Mapping(target = "donViCha", ignore = true)
    @Mapping(target = "donViCon", ignore = true)
    @Mapping(target = "capDonVi", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "isDeleted", ignore = true)
    DonViEntity toEntity(DonviRequest request);


    @Mapping(target = "donViCha", source = "donViCha.tenDonvi")
    @Mapping(target = "donViCon", source = "donViCon")
    DonViResponse toResponse(DonViEntity donViEntity);


    @AfterMapping
    default void formatKyHieu(
            DonViEntity entity,
            @MappingTarget DonViResponse response
    ) {

        if (entity.getKyhieuDonvi() != null) {
            response.setKyhieuDonvi(
                    formatKyHieu(entity.getKyhieuDonvi())
            );
        }

        response.setKyhieuDayDu(
                kyhieuDayDu(entity)
        );
    }


    // =====================================================
    // Format ký hiệu
    // =====================================================

    @Named("formatKyHieu")
    default String formatKyHieu(String kyHieu) {

        if (kyHieu == null) {
            return null;
        }

        kyHieu = kyHieu.trim();

        // BHC-KT giữ nguyên hoàn toàn
        if ("BHC-KT".equalsIgnoreCase(kyHieu)) {
            return kyHieu;
        }

        // Các ký hiệu bình thường thì cắt tại "-"
        return kyHieu.split("-")[0].trim();
    }


    // =====================================================
    // Ghép ký hiệu đầy đủ
    // =====================================================

    default String kyhieuDayDu(DonViEntity entity) {

        StringBuilder sb = new StringBuilder();

        Set<String> visited = new HashSet<>();

        DonViEntity cur = entity;

        while (cur != null
                && cur.getKyhieuDonvi() != null
                && cur.getMaDonVi() != null
                && visited.add(cur.getMaDonVi())) {

            String segment = formatKyHieu(
                    cur.getKyhieuDonvi()
            );

            // Bỏ qua ký hiệu CH/e, CH/f,...
            if (!"CH/e".equalsIgnoreCase(segment)
                    && !segment.startsWith("CH/")) {

                if (sb.length() > 0) {
                    sb.append("/");
                }

                sb.append(segment);
            }

            cur = cur.getDonViCha();
        }

        return sb.toString();
    }


    @Mapping(target = "donViCha", ignore = true)
    @Mapping(target = "donViCon", ignore = true)
    @Mapping(target = "capDonVi", ignore = true)
    @Mapping(target = "maDonVi", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "isDeleted", ignore = true)
    void update(
            @MappingTarget DonViEntity donVi,
            DonviForm update
    );


    default List<String> map(List<DonViEntity> donViEntities) {

        if (donViEntities == null) {
            return List.of();
        }

        return donViEntities.stream()
                .map(DonViEntity::getTenDonvi)
                .toList();
    }
}