import './App.css';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import HomePage from './pages/homePage/HomePage';
import Layout from './layout/Layout';
import DetailPage from './pages/detailPage/ProductDetailPage';
import CartDetail from './pages/cartPage/CartDetail';
import WishlistDetail from './pages/wishlistPage/wishlistDetail';
import Category from './pages/categoryPage/Category';
import SubCategory from './pages/subcategoryPage/SubCategoryPage';
import ProfileUser from './pages/profilePage/ProfileUser';
import AddressPage from './pages/addressPage/AddressPage';
import LayoutProfile from './layout/LayoutProfile';
import TrackingPage from './pages/trackingPage/TrackingPage';
import OrderPage from './pages/orderPage/OrderPage';
import NotFoundPage from './pages/notFoundPage/notFoundPage';
import ForgotPasswordPage from './pages/forgotPassword/forgotPassword';
import RegisterPage from './pages/registerPage/registerPage';
import SuccessPage from './components/successPage/SuccessPage';
import changePassword from './pages/profilePage/changePassword';
import ErrorPage from './components/error/ErrorPage';
import SearchPage from './pages/searchPage/SearchPage';
import SignInPage from './pages/loginPage/SignInPage';
import LayoutAdmin from './layout/LayoutAdmin';
import AdminPage from './pages/adminPage/dashboardPage/AdminPage';
import AdminProduct from './pages/adminPage/productPage/AdminProduct';
import AdminCategory from './pages/adminPage/categoryPage/AdminCategory';
import AdminUser from './pages/adminPage/userPage/AdminUser';
import AdminOrder from './pages/adminPage/orderPage/AdminOrder';
import AdminProductAdd from './pages/adminPage/productPage/addProductPage/AdminProductAdd';
import UpdateProduct from './pages/adminPage/productPage/updateProductPage/UpdateProduct'; import ViewProduct from './pages/adminPage/productPage/viewProductPage/ViewProduct';
import AdminRole from './pages/adminPage/rolePage/AdminRole';
import AdminInventory from './pages/adminPage/inventoryPage/AdminInventory';
import AdminBranch from './pages/adminPage/branchPage/AdminBranch';
import { AREAS } from './components/navbarAdmin/adminMenu';
import AdminWishlist from './pages/adminPage/wishlistPage/AdminWishlist';
;
// import AdminDashboardPage from './pages/adminPage/AdminDashboardPage';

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

          {/* <Route path="/admin/dashboard" element={<Layout Component={AdminDashboardPage} />} /> */}
          {/* <Route path="/" element={<About />} /> */}
          {/* <Route path="dashboard" element={<Dashboard />} /> */}
        </Routes>
      </BrowserRouter>
    </div>
  );
}

export default App;
