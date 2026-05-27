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

const DocumentsPage = () => {
  const navigate = useNavigate();
  const [documents, setDocuments] = useState<Document[]>([]);
  const [loading, setLoading] = useState(true);
  const [searchTerm, setSearchTerm] = useState("");
  const [page, setPage] = useState(1);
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

  const handleExtract = (documentId: number) => {
    navigate(`/ocr/results/${documentId}`);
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

  return (
    <Container maxWidth="lg" sx={{ py: 4 }}>
      <Box sx={{ mb: 4 }}>
        <Typography variant="h4" sx={{ mb: 3, fontWeight: "bold" }}>
          📄 Danh sách Hóa đơn
        </Typography>

        <Box sx={{ display: "flex", gap: 2, mb: 3 }}>
          <TextField
            placeholder="Tìm kiếm tài liệu..."
            variant="outlined"
            size="small"
            value={searchTerm}
            onChange={(e) => {
              setSearchTerm(e.target.value);
              setPage(1);
            }}
            sx={{ flex: 1, maxWidth: 300 }}
          />
          <Button
            variant="contained"
            onClick={() => navigate("/upload")}
            sx={{ textTransform: "none" }}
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
          <TableContainer component={Paper}>
            <Table>
              <TableHead sx={{ backgroundColor: "#f5f5f5" }}>
                <TableRow>
                  <TableCell sx={{ fontWeight: "bold" }}>Tên tệp</TableCell>
                  <TableCell align="right" sx={{ fontWeight: "bold" }}>
                    Kích thước
                  </TableCell>
                  <TableCell sx={{ fontWeight: "bold" }}>Loại</TableCell>
                  <TableCell sx={{ fontWeight: "bold" }}>Tải lên</TableCell>
                  <TableCell align="center" sx={{ fontWeight: "bold" }}>
                    Hành động
                  </TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {paginatedDocuments.map((doc) => (
                  <TableRow key={doc.id} hover>
                    <TableCell>{doc.fileName}</TableCell>
                    <TableCell align="right">
                      {(doc.fileSize / 1024).toFixed(2)} KB
                    </TableCell>
                    <TableCell>{doc.documentTypeName}</TableCell>
                    <TableCell>
                      {doc.uploadedAt &&
                      !isNaN(new Date(doc.uploadedAt).getTime())
                        ? formatDistanceToNow(new Date(doc.uploadedAt), {
                            locale: vi,
                            addSuffix: true,
                          })
                        : "-"}
                    </TableCell>
                    <TableCell align="center">
                      <Button
                        size="small"
                        variant="contained"
                        color="primary"
                        onClick={() => handleExtract(doc.id)}
                        sx={{ mr: 1, textTransform: "none" }}
                      >
                        Trích xuất
                      </Button>
                      <Button
                        size="small"
                        variant="outlined"
                        color="error"
                        onClick={() => handleDelete(doc.id)}
                        sx={{ textTransform: "none" }}
                      >
                        Xóa
                      </Button>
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
  );
};

export default DocumentsPage;
