import { useEffect, useState } from "react";
import { notification } from "antd";
import { errorMessage } from "../../service/errorMessage";

/**
 * Danh sách phân trang và tìm kiếm ở server.
 * @param fetchPage (page từ 0, size, từ khoá) => request. Phải là hàm khai báo ngoài component.
 */
export function usePagedList(fetchPage, size) {
  const [items, setItems] = useState([]);
  const [totalPages, setTotalPages] = useState(0);
  // Từ khoá và trang đổi cùng lúc: tìm mới luôn về trang 1
  const [query, setQuery] = useState({ term: "", page: 1 });

  useEffect(() => {
    let stale = false; // kết quả của lần gõ trước về trễ thì bỏ
    const timer = setTimeout(() => {
      fetchPage(query.page - 1, size, query.term)
        .then((res) => {
          if (stale) return;
          setItems(res.data.items);
          setTotalPages(res.data.totalPages);
        })
        .catch((err) => {
          if (!stale) notification.error({ message: "Không tải được danh sách", description: errorMessage(err) });
        });
    }, query.term ? 300 : 0);
    return () => {
      stale = true;
      clearTimeout(timer);
    };
  }, [fetchPage, size, query]);

  return {
    items,
    setItems,
    totalPages,
    currentPage: query.page,
    setCurrentPage: (page) => setQuery((prev) => ({ ...prev, page })),
    searchTerm: query.term,
    setSearchTerm: (term) => setQuery({ term, page: 1 }),
  };
}
