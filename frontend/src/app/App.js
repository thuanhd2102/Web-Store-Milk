import './App.css';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import HomePage from '../features/product/home/HomePage';
import Layout from './layouts/Layout';
import DetailPage from '../features/product/detail/ProductDetailPage';
import CartDetail from '../features/cart/CartDetail';
import WishlistDetail from '../features/wishlist/wishlistDetail';
import Category from '../features/product/category/Category';
import SubCategory from '../features/product/subcategory/SubCategoryPage';
import ProfileUser from '../features/account/profile/ProfileUser';
import AddressPage from '../features/account/address/AddressPage';
import LayoutProfile from './layouts/LayoutProfile';
import TrackingPage from '../features/order/tracking/TrackingPage';
import OrderPage from '../features/order/checkout/OrderPage';
import NotFoundPage from './pages/notFoundPage';
import ForgotPasswordPage from '../features/account/password/forgotPassword';
import RegisterPage from '../features/account/register/registerPage';
import SuccessPage from '../features/order/result/SuccessPage';
import changePassword from '../features/account/password/changePassword';
import ErrorPage from '../features/order/result/ErrorPage';
import SearchPage from '../features/product/search/SearchPage';
import SignInPage from '../features/account/login/SignInPage';
import LayoutAdmin from './layouts/LayoutAdmin';
import AdminPage from '../features/admin/dashboard/AdminPage';
import AdminProduct from '../features/admin/product/AdminProduct';
import AdminCategory from '../features/admin/category/AdminCategory';
import AdminUser from '../features/admin/user/AdminUser';
import AdminOrder from '../features/admin/order/AdminOrder';
import AdminProductAdd from '../features/admin/product/add/AdminProductAdd';
import UpdateProduct from '../features/admin/product/update/UpdateProduct'; import ViewProduct from '../features/admin/product/view/ViewProduct';
import AdminRole from '../features/admin/role/AdminRole';
import AdminInventory from '../features/admin/inventory/AdminInventory';
import AdminBranch from '../features/admin/branch/AdminBranch';
import { AREAS } from './layouts/admin/adminMenu';
import AdminWishlist from '../features/admin/wishlist/AdminWishlist';

function App() {
  return (
    <div className="min-h-screen">
      <BrowserRouter>
        <Routes>
          <Route path="*" element={<Layout Component={NotFoundPage} />} />
          <Route path="/" element={<Layout Component={HomePage} />} />
          <Route path="/signin" element={<Layout Component={SignInPage} />} />
          <Route path="/signup" element={<Layout Component={RegisterPage} />} />
          <Route path="/reset-password" element={<Layout Component={ForgotPasswordPage} />} />
          <Route path="/product/:productId" element={<Layout Component={DetailPage} />} />
          <Route path="/category/:slug" element={<Layout Component={Category} />} />
          <Route path="/subcategory/:subCategoryId" element={<Layout Component={SubCategory} />} />
          <Route path="/search/:name" element={<Layout Component={SearchPage} />} />
          <Route path="/cart" element={<Layout Component={CartDetail} />} />
          <Route path="/wishlist" element={<Layout Component={WishlistDetail} />} />
          <Route path="/checkout" element={<OrderPage />} />
          <Route path="/order-success" element={<Layout Component={() => <SuccessPage message={"Đơn hàng đã được tạo thành công"} />} />} />
          <Route path="/order-error" element={<Layout Component={() => <ErrorPage message={"Có lỗi xảy ra khi tạo đơn hàng. Vui lòng thử lại!"} />} />} />
          <Route path="/account/profile" element={<LayoutProfile Component={ProfileUser} />} />
          <Route path="/account/address" element={<LayoutProfile Component={AddressPage} />} />
          <Route path="/account/tracking" element={<LayoutProfile Component={TrackingPage} />} />
          <Route path="/account/changePassword" element={<LayoutProfile Component={changePassword} />} />

          <Route path="/admin" element={<LayoutAdmin anyOf={AREAS.dashboard} Component={AdminPage} />} />
          <Route path="/admin/product" element={<LayoutAdmin anyOf={AREAS.product} Component={AdminProduct} />} />
          <Route path="/admin/product/add" element={<LayoutAdmin anyOf={["product:create"]} Component={AdminProductAdd} />} />
          <Route path="/admin/product/update/:productId" element={<LayoutAdmin anyOf={["product:update"]} Component={UpdateProduct} />} />
          <Route path="/admin/product/detail/:productId" element={<LayoutAdmin anyOf={AREAS.product} Component={ViewProduct} />} />
          <Route path="/admin/category" element={<LayoutAdmin anyOf={["category:manage"]} Component={AdminCategory} />} />
          <Route path="/admin/user" element={<LayoutAdmin anyOf={AREAS.user} Component={AdminUser} />} />
          <Route path="/admin/order" element={<LayoutAdmin anyOf={AREAS.order} Component={AdminOrder} />} />
          <Route path="/admin/wishlist" element={<LayoutAdmin anyOf={AREAS.user} Component={AdminWishlist} />} />
          <Route path="/admin/inventory" element={<LayoutAdmin anyOf={AREAS.inventory} Component={AdminInventory} />} />
          <Route path="/admin/branch" element={<LayoutAdmin anyOf={AREAS.branch} Component={AdminBranch} />} />
          <Route path="/admin/role" element={<LayoutAdmin anyOf={AREAS.role} Component={AdminRole} />} />

        </Routes>
      </BrowserRouter>
    </div>
  );
}

export default App;
