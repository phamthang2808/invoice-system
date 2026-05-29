import apiClient from "@/services/apiClient";
import { Document } from "@/types";
import {
  Box,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Container,
  Pagination,
  Paper,
  Snackbar,
  Alert,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from "@mui/material";
import { formatDistanceToNow } from "date-fns";
import { vi } from "date-fns/locale";
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import * as XLSX from "xlsx";

const DocumentsPage = () => {
  const navigate = useNavigate();
  const [documents, setDocuments] = useState<Document[]>([]);
  const [loading, setLoading] = useState(true);
  const [searchTerm, setSearchTerm] = useState("");
  const [page, setPage] = useState(1);
  const [extractingId, setExtractingId] = useState<number | null>(null);
  const [snackbar, setSnackbar] = useState<{ open: boolean; message: string; severity: "success" | "error" }>({
    open: false,
    message: "",
    severity: "success",
  });
  const itemsPerPage = 10;

  useEffect(() => {
    loadDocuments();
  }, []);

  const loadDocuments = async () => {
    try {
      setLoading(true);
      const response = await apiClient.get("/documents");
      setDocuments(response.data.data || response.data || []);
    } catch (error) {
      console.error("Error loading documents:", error);
    } finally {
      setLoading(false);
    }
  };

  const filteredDocuments = documents.filter((doc) =>
    doc.fileName.toLowerCase().includes(searchTerm.toLowerCase()),
  );

  const paginatedDocuments = filteredDocuments.slice(
    (page - 1) * itemsPerPage,
    page * itemsPerPage,
  );

  const handleExtract = async (documentId: number) => {
    setExtractingId(documentId);
    try {
      // Gọi API OCR để bắt đầu trích xuất
      const response = await apiClient.post(`/ocr/extract/${documentId}`);
      const result = response.data?.data || response.data;
      const resultId = result?.id;

      if (resultId) {
        // Có result ID → navigate đến trang xem kết quả
        navigate(`/ocr/result/${resultId}`);
      } else {
        // Fallback: navigate bằng documentId để load latest result
        navigate(`/ocr/document/${documentId}`);
      }
    } catch (error: any) {
      console.error("Extraction failed:", error);
      const msg = error.response?.data?.message || error.message || "Trích xuất thất bại";
      setSnackbar({ open: true, message: msg, severity: "error" });
    } finally {
      setExtractingId(null);
    }
  };

  const handleDelete = async (documentId: number) => {
    if (window.confirm("Bạn chắc chắn muốn xóa tài liệu này?")) {
      try {
        await apiClient.delete(`/documents/${documentId}`);
        loadDocuments();
      } catch (error) {
        console.error("Error deleting document:", error);
      }
    }
  };

  const handleExportExcel = async () => {
    try {
      setLoading(true);
      const response = await apiClient.get("/ocr/my-results");
      const results = response.data.data || response.data || [];
      
      const excelData = results.map((res: any) => ({
        "Tên tệp": res.fileName,
        "Số hóa đơn": res.extractedFields?.invoiceNumber || "",
        "Ngày hóa đơn": res.extractedFields?.invoiceDate || "",
        "Mã số thuế": res.extractedFields?.taxId || "",
        "Nhà cung cấp": res.extractedFields?.vendorName || "",
        "Đơn vị mua": res.extractedFields?.buyerName || "",
        "Tiền trước thuế": res.extractedFields?.subTotal || "",
        "Thuế GTGT": res.extractedFields?.vat || "",
        "Tổng tiền": res.extractedFields?.totalAmount || "",
        "Tiền tệ": res.extractedFields?.currency || "",
        "Trạng thái": res.status,
      }));

      const worksheet = XLSX.utils.json_to_sheet(excelData);
      const workbook = XLSX.utils.book_new();
      XLSX.utils.book_append_sheet(workbook, worksheet, "Hóa đơn");
      XLSX.writeFile(workbook, "Danh_sach_hoa_don.xlsx");
      
      setSnackbar({ open: true, message: "Xuất Excel thành công", severity: "success" });
    } catch (error) {
      console.error("Export failed:", error);
      setSnackbar({ open: true, message: "Lỗi khi xuất Excel", severity: "error" });
    } finally {
      setLoading(false);
    }
  };

  return (
    <>
    <Container maxWidth="lg" sx={{ py: 4 }}>
      <Box sx={{ mb: 4 }}>
        <Typography variant="h4" sx={{ mb: 3, fontWeight: "bold", fontSize: { xs: "1.4rem", sm: "2.125rem" } }}>
          📄 Danh sách Hóa đơn
        </Typography>

        <Box sx={{ display: "flex", flexWrap: "wrap", gap: 1.5, mb: 3 }}>
          <TextField
            placeholder="Tìm kiếm tài liệu..."
            variant="outlined"
            size="small"
            value={searchTerm}
            onChange={(e) => {
              setSearchTerm(e.target.value);
              setPage(1);
            }}
            sx={{ flex: 1, minWidth: 160, maxWidth: 300 }}
          />
          <Button
            variant="contained"
            color="success"
            onClick={handleExportExcel}
            size="small"
            sx={{ textTransform: "none", whiteSpace: "nowrap" }}
          >
            📊 Xuất Excel
          </Button>
          <Button
            variant="contained"
            onClick={() => navigate("/upload")}
            size="small"
            sx={{ textTransform: "none", whiteSpace: "nowrap" }}
          >
            ➕ Tải lên tài liệu mới
          </Button>
        </Box>
      </Box>

      {loading ? (
        <Box sx={{ display: "flex", justifyContent: "center", py: 4 }}>
          <CircularProgress />
        </Box>
      ) : paginatedDocuments.length > 0 ? (
        <>
          <TableContainer component={Paper} sx={{ overflowX: "auto" }}>
            <Table sx={{ minWidth: 480 }}>
              <TableHead sx={{ backgroundColor: "#f5f5f5" }}>
                <TableRow>
                  <TableCell sx={{ fontWeight: "bold" }}>Tên tệp</TableCell>
                  <TableCell align="right" sx={{ fontWeight: "bold", display: { xs: "none", sm: "table-cell" } }}>
                    Kích thước
                  </TableCell>
                  <TableCell sx={{ fontWeight: "bold", display: { xs: "none", md: "table-cell" } }}>Loại</TableCell>
                  <TableCell sx={{ fontWeight: "bold", display: { xs: "none", sm: "table-cell" } }}>Tải lên</TableCell>
                  <TableCell align="center" sx={{ fontWeight: "bold" }}>
                    Hành động
                  </TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {paginatedDocuments.map((doc) => (
                  <TableRow key={doc.id} hover>
                    <TableCell sx={{ maxWidth: 160, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{doc.fileName}</TableCell>
                    <TableCell align="right" sx={{ display: { xs: "none", sm: "table-cell" } }}>
                      {(doc.fileSize / 1024).toFixed(2)} KB
                    </TableCell>
                    <TableCell sx={{ display: { xs: "none", md: "table-cell" } }}>{doc.documentTypeName}</TableCell>
                    <TableCell sx={{ display: { xs: "none", sm: "table-cell" }, whiteSpace: "nowrap" }}>
                      {doc.uploadedAt &&
                      !isNaN(new Date(doc.uploadedAt).getTime())
                        ? formatDistanceToNow(new Date(doc.uploadedAt), {
                            locale: vi,
                            addSuffix: true,
                          })
                        : "-"}
                    </TableCell>
                    <TableCell align="center">
                      <Box sx={{ display: "flex", flexWrap: "wrap", gap: 0.5, justifyContent: "center" }}>
                        <Button
                          size="small"
                          variant="contained"
                          color="primary"
                          onClick={() => handleExtract(doc.id)}
                          disabled={extractingId === doc.id}
                          startIcon={
                            extractingId === doc.id ? (
                              <CircularProgress size={12} color="inherit" />
                            ) : undefined
                          }
                          sx={{ textTransform: "none", fontSize: "0.7rem", minWidth: 90 }}
                        >
                          {extractingId === doc.id ? "Đang xử lý..." : "Trích xuất"}
                        </Button>
                        <Button
                          size="small"
                          variant="outlined"
                          color="error"
                          onClick={() => handleDelete(doc.id)}
                          sx={{ textTransform: "none", fontSize: "0.7rem" }}
                        >
                          Xóa
                        </Button>
                      </Box>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>

          <Box sx={{ display: "flex", justifyContent: "center", mt: 3 }}>
            <Pagination
              count={Math.ceil(filteredDocuments.length / itemsPerPage)}
              page={page}
              onChange={(_, value) => setPage(value)}
              color="primary"
            />
          </Box>
        </>
      ) : (
        <Card>
          <CardContent sx={{ textAlign: "center", py: 6 }}>
            <Typography color="textSecondary" sx={{ mb: 2 }}>
              Chưa có tài liệu nào
            </Typography>
            <Button
              variant="contained"
              onClick={() => navigate("/upload")}
              sx={{ textTransform: "none" }}
            >
              Tải lên tài liệu đầu tiên
            </Button>
          </CardContent>
        </Card>
      )}
    </Container>

    {/* Snackbar thông báo */}
    <Snackbar
      open={snackbar.open}
      autoHideDuration={5000}
      onClose={() => setSnackbar((s) => ({ ...s, open: false }))}
      anchorOrigin={{ vertical: "bottom", horizontal: "center" }}
    >
      <Alert
        severity={snackbar.severity}
        onClose={() => setSnackbar((s) => ({ ...s, open: false }))}
        sx={{ width: "100%" }}
      >
        {snackbar.message}
      </Alert>
    </Snackbar>
    </>
  );
};

export default DocumentsPage;
