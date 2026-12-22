package minhtc.vn.supermarketposbackend.dto.response;

public record ExchangeOrderResponse(
        ReturnOrderResponse returnOrder,
        SaleOrderResponse newOrder,
        /** Chênh lệch = tiền đơn mới - tiền hoàn (>0 khách trả thêm, <0 hoàn tiền mặt) */
        Long netDifference,
        Long customerPaidExtra,
        Long storeCashRefunded
) {
}