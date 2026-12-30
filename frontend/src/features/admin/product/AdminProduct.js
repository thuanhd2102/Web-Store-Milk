import { Link } from "react-router-dom";
import "./AdminProduct.css";
import { useState } from "react";
import { meBeSrc } from "../../../shared/api/meBeSrc";
import Pagination from "../../../shared/components/pagination/Pagination";
import { usePagedList } from "../../../shared/components/pagination/usePagedList";
import PopupDeleteProduct from "./delete/PopupDeleteProduct";

export default function AdminProduct() {
  const {
    items: currentProducts, totalPages, currentPage, setCurrentPage, searchTerm, setSearchTerm,
  } = usePagedList(meBeSrc.getProductPage, 15);

  /**
   * Handle Delete Product Id
   */
  const [activeProductId, setActiveProductId] = useState(null);
  const [showModalDelete, setShowModalDelete] = useState(false);

  const handleDeleteProduct = (id) => {
    setActiveProductId(id);
    setShowModalDelete(true);
  }
  //-----End-----//


  return (
    <div className="admin-product">
      <PopupDeleteProduct show={showModalDelete} handleClose={() => setShowModalDelete(false)} productId={activeProductId} />

      <h1 className="header-product">Quản lý sản phẩm</h1>

      <div className="admin-product_action">
        <Link to={'/admin/product/add'}>
          <button className="btn-add_product"> + Thêm sản phẩm mới</button>
        </Link>
        <div className="admin-product_search">
          <input type="text" className="admin-product_searchinput" placeholder="Nhập sản phẩm cần tìm" onChange={(event) => setSearchTerm(event.target.value)} value={searchTerm} />
          <i id="search" className="fa-solid fa-magnifying-glass"></i>
        </div>
      </div>


      {/* Table Product */}
      <div className="box-product">
        <table className="product-list">
          <thead>
            <tr>
              <th>ID</th>
              <th>Ảnh</th>
              <th style={{ textAlign: "left" }}>Tên sản phẩm</th>
              <th>Trạng thái</th>
              <th>Loại sản phẩm</th>
              <th>Giá giảm</th>
              <th>Đơn Giá</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          {currentProducts.map(product => (
            <tbody key={product.productId}>
              <tr>
                <td>{product.productId}</td>
                <td>
                  <img className="product-image" src={product.images}></img>
                </td>
                <td style={{ textAlign: "left" }}>{product.name}</td>
                <td style={{ color: product.status === 'Hết hàng' ? 'red' : 'black' }}>
                  {product.status}
                </td>
                <td>{product.subCategory.category.name}</td>
                <td>{product.salePrice > 0 ? product.salePrice.toLocaleString() : product.price.toLocaleString()} đ</td>
                <td>{(product.price).toLocaleString()} đ</td>
                <td style={{ textAlign: "end" }}>
                  <div className="action">
                    <a className="delete btn btn-danger btn-sm" onClick={() => handleDeleteProduct(product.productId)}>
                      <i className="fa-solid fa-trash"></i>
                    </a>
                    <Link className="view btn btn-warning btn-sm" to={`/admin/product/detail/${product.productId}`}>
                      <i className="fa-solid fa-eye"></i>
                    </Link>
                    <Link className="edit btn btn-success btn-sm" to={`/admin/product/update/${product.productId}`}>
                      <i className="fa-solid fa-pen-to-square"></i>
                    </Link>
                  </div>
                </td>
              </tr>
            </tbody>
          ))}
        </table>
        {/* ----End----- */}
      </div>

      <Pagination
        currentPage={currentPage}
        totalPages={totalPages}
        onPageChange={setCurrentPage}
      />
    </div>
  );
}
