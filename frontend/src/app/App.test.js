import { render, screen } from "@testing-library/react";
import { Provider } from "react-redux";
import { applyMiddleware, createStore } from "redux";
import { thunk } from "redux-thunk";
import App from "./App";
import { rootReducer } from "./store/rootReducer";
import { https } from "../shared/api/config";

const openAt = (path) => {
    window.history.pushState({}, "", path);
    render(<Provider store={createStore(rootReducer, applyMiddleware(thunk))}><App /></Provider>);
};

beforeEach(() => {
    localStorage.clear();
    // BE giả: mọi API đều trả danh sách rỗng
    https.defaults.adapter = async (config) => ({
        config, status: 200, headers: {},
        data: { status: 200, message: "Success", data: [], pageSize: null, currentPage: null },
    });
});

test("trang chủ mở được khi chưa có sản phẩm nào", async () => {
    openAt("/");
    expect((await screen.findAllByText(/sản phẩm/i)).length).toBeGreaterThan(0);
});

test("đường dẫn lạ thì hiện trang 404", async () => {
    openAt("/khong-co-trang-nay");
    expect(await screen.findByText("TRỞ VỀ TRANG CHỦ")).toBeInTheDocument();
});

test("chưa đăng nhập mà vào trang quản trị thì về trang đăng nhập", async () => {
    openAt("/admin/product");
    expect(await screen.findByText("Chào mừng bạn đã trở lại!")).toBeInTheDocument();
    expect(window.location.pathname).toBe("/signin");
});
