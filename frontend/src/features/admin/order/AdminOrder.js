import { useEffect, useState } from "react";
import "./AdminOrder.css";
import { meBeSrc } from "../../../shared/api/meBeSrc";
import { errorMessage } from "../../../shared/utils/errorMessage";
import { Modal, notification } from "antd";
import Pagination from "../../../shared/components/pagination/Pagination";
import TrackingPopup from "../../order/detail/TrackingPopup";

const SELECTABLE_STATUSES = ["Chờ xác nhận", "Đang được xử lý", "Đang giao", "Đã giao", "Đã hủy"];
// Đơn đã kết thúc: BE không cho đổi trạng thái nữa
const CLOSED_STATUSES = ["Đã giao", "Đã hủy", "Hoàn trả"];

export default function AdminOrder() {

  /**
   * Orders of the current page, newest first (paged by the server)
   */
  const ordersPerPage = 15;
  const [orders, setOrders] = useState([]);
  const [currentPage, setCurrentPage] = useState(1);
  const [totalPages, setTotalPages] = useState(0);
  useEffect(() => {
    meBeSrc.getOrderPage(currentPage - 1, ordersPerPage)
      .then((res) => {
        setOrders(res.data.items);
        setTotalPages(res.data.totalPages);
      })
      .catch((err) => {
        notification.error({ message: "Không tải được đơn hàng", description: errorMessage(err) });
      });
  }, [currentPage]);
  //-----End-----//


  //---------------------------------OrderDetail----------------------------`-----//
  const [showModalOrderDetail, setShowModalOrderDetail] = useState(false);

  /**
   * Call API to get order detail
   */
  const [activeOrderId, setActiveOrderId] = useState(null);
  const [orderDetail, setOrderDetail] = useState([]);

  const handleOrderDetail = (orderId) => {
    setActiveOrderId(orderId);
    setShowModalOrderDetail(true);

    meBeSrc.getOrderDetail(orderId)
      .then((res) => {
        setOrderDetail(res.data);
      })
      .catch((err) => {
        console.log("Error fetching orders", err);
      });
  };
  //-----End-----//
  //---------------------------------End---------------------------------//


  /**
   * Search Order
   */
  const [searchTerm, setSearchTerm] = useState("");
  const [searchedOrder, setSearchedOrder] = useState(null);

  useEffect(() => {
    if (searchTerm) {
      meBeSrc.getSearchOrderByCode(searchTerm)
        .then((res) => {
          setSearchedOrder(res.data);
        })
        .catch((err) => {
          console.log("Error fetching product", err);
        });
    } else {
      setSearchedOrder(null);
    }
  }, [searchTerm]);

  const handleSearchChange = (event) => {
    setSearchTerm(event.target.value);
  };
  //-----End-----//


  const handlePageChange = (pageNumber) => {
    setCurrentPage(pageNumber);
  };


  /**
   * Update order status
   */
  const saveStatus = (orderId, newStatus) => {
    meBeSrc.putStatusOrder({ orderId, status: newStatus })
      .then(() => {
        const apply = (order) => (order?.orderId === orderId ? { ...order, status: newStatus } : order);
        setOrders((prev) => prev.map(apply));
        setSearchedOrder(apply);
        notification.success({ message: "Đã đổi trạng thái đơn" });
      })
      .catch(err => {
        notification.error({ message: "Không đổi được trạng thái đơn", description: errorMessage(err) });
      });
  };

  // Giao xong hoặc huỷ là không đổi lại được nữa nên phải hỏi trước
  const CONFIRM = {
    "Đã hủy": "Hủy đơn này? Hàng sẽ được trả về kho và không mở lại đơn được.",
    "Đã giao": "Đánh dấu đã giao? Đơn được tính là đã thanh toán và không đổi lại được.",
  };

  const handleStatusChange = (orderId, newStatus) => {
    if (!CONFIRM[newStatus]) {
      saveStatus(orderId, newStatus);
      return;
    }
    Modal.confirm({
      title: CONFIRM[newStatus],
      okText: "Đồng ý",
      cancelText: "Không",
      onOk: () => saveStatus(orderId, newStatus),
    });
  };
  //-----End-----//


  return (
    <div className="admin-order">
      <TrackingPopup show={showModalOrderDetail} handleClose={() => setShowModalOrderDetail(false)} orderId={activeOrderId} />

      <h1>Quản lý đơn hàng</h1>

      <div className="admin-order_action">
        <div className="admin-order_search">
          <input type="text" className="admin-order_searchinput" placeholder="Nhập mã đơn hàng" onChange={handleSearchChange} value={searchTerm} />
          <i id="search" className="fa-solid fa-magnifying-glass"></i>
        </div>
      </div>

      <div className="box-order">
        <table className="order-list">
          <thead>
            <tr>
              <th>ID</th>
              <th style={{ textAlign: "left" }}>Người đặt</th>
              <th style={{ textAlign: "left" }}>Email</th>
              <th>Ngày đặt</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>

          <tbody>
            {(searchedOrder ? [searchedOrder] : orders).map((order) => (
              <tr key={order.orderId}>
                <td>{order.orderId}</td>
                <td style={{ textAlign: "left" }}>{order.firstName} {order.lastName}</td>
                <td style={{ textAlign: "left" }}>{order.email}</td>
                <td>{new Date(order.createdAt).toLocaleDateString()}</td>
                <td>
                  <select
                    className="custom-select"
                    value={order.status}
                    disabled={CLOSED_STATUSES.includes(order.status)}
                    onChange={(e) => handleStatusChange(order.orderId, e.target.value)}
                  >
                    {!SELECTABLE_STATUSES.includes(order.status) && <option value={order.status}>{order.status}</option>}
                    {SELECTABLE_STATUSES.map((status) => <option key={status} value={status}>{status}</option>)}
                  </select>
                </td>
                <td>
                  <a className="view btn btn-warning btn-sm" onClick={() => handleOrderDetail(order.orderId)}>
                    <i className="fa-solid fa-eye"></i>
                  </a>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {!searchedOrder && (
        <Pagination
          currentPage={currentPage}
          totalPages={totalPages}
          onPageChange={handlePageChange}
        />
      )}
    </div>
  );
}
