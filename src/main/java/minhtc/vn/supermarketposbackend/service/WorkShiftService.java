package minhtc.vn.supermarketposbackend.service;

import minhtc.vn.supermarketposbackend.dto.request.ShiftCloseRequest;
import minhtc.vn.supermarketposbackend.dto.request.ShiftOpenRequest;
import minhtc.vn.supermarketposbackend.dto.response.WorkShiftResponse;
import minhtc.vn.supermarketposbackend.entity.WorkShift;

import java.util.List;

public interface WorkShiftService {

    WorkShiftResponse openShift(ShiftOpenRequest request);

    WorkShiftResponse closeShift(Long shiftId, ShiftCloseRequest request);

    WorkShiftResponse getCurrentOpenShift();

    WorkShiftResponse findById(Long id);

    List<WorkShiftResponse> findAllInScope();

    List<WorkShiftResponse> findOver24HourOpenShifts();

    /**
     * Kiểm tra ca đang mở tại chi nhánh (theo cấu hình requireShiftOpen hoặc bắt buộc cho giao dịch tiền mặt).
     */
    WorkShift requireOpenShift(Long branchId, boolean mandatory);

    void recordCashSale(Long shiftId, long netCashReceived);

    void recordCashRefund(Long shiftId, long refundCashAmount);
}