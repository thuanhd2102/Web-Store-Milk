import { render, screen } from "@testing-library/react";
import TrackingPopup from "./TrackingPopup";
import { meBeSrc } from "../../../shared/api/meBeSrc";

jest.mock("../../../shared/api/meBeSrc", () => ({ meBeSrc: { getOrderDetail: jest.fn() } }));

test("hiện số tiền của đơn, không tự cộng lại từ các món", async () => {
    const order = { orderCode: "ABC", firstName: "A", lastName: "B", createdAt: "2026-12-30T01:00:00Z",
        subtotal: 130000, discountAmount: 30000, voucherCode: "GIAM30", totalAmount: 100000 };
    meBeSrc.getOrderDetail.mockResolvedValue({ data: [
        { odId: 1, order, quantity: 1, price: 100000, salePrice: 80000, product: { name: "Sữa A" } },
        { odId: 2, order, quantity: 1, price: 50000, salePrice: 0, product: { name: "Bỉm B" } },
    ] });

    render(<TrackingPopup show orderId={1} handleClose={() => {}} />);

    expect(await screen.findByText("Sữa A")).toBeInTheDocument();
    expect(screen.getByText("80.000đ")).toBeInTheDocument();
    expect(screen.getByText("50.000đ")).toBeInTheDocument();
    expect(screen.getByText("100.000đ")).toBeInTheDocument();
    expect(screen.getByText(/giảm 30\.000đ.*GIAM30/)).toBeInTheDocument();
});
