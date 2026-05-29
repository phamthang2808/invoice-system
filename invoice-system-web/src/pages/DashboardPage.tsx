import { authService } from "@/services/authService";
import { useAuthStore } from "@/services/authStore";
import { dashboardService, documentService } from "@/services/documentService";
import { DashboardStats, Document } from "@/types";
import {
  Alert,
  AppBar,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Container,
  Grid,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Toolbar,
  Typography,
} from "@mui/material";
import { format } from "date-fns";
import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";

const DashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const { user, logout } = useAuthStore();
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [documents, setDocuments] = useState<Document[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    loadDashboardData();
  }, []);

  const loadDashboardData = async () => {
    try {
      setLoading(true);
      setError(null);

      console.log("Loading dashboard stats...");
      const statsData = await dashboardService.getDashboardStats();
      console.log("Dashboard stats received:", statsData);

      console.log("Loading documents...");
      const docsData = await documentService.getAllDocuments();
      console.log("Documents received:", docsData);

      setStats(statsData);
      setDocuments(docsData.slice(0, 10));
    } catch (error: any) {
      console.error("Failed to load dashboard data:", error);
      setError(error.message || "Failed to load dashboard data");

      // Set default stats to show something
      setStats({
        totalDocuments: 0,
        pendingDocuments: 0,
        completedDocuments: 0,
        failedDocuments: 0,
        totalCompanies: 0,
        totalUsers: 0,
        successRate: 0,
      });
    } finally {
      setLoading(false);
    }
  };

  const handleLogout = () => {
    authService.logout();
    logout();
    navigate("/login");
  };

  const handleUpload = () => {
    navigate("/upload");
  };

  const handleViewDocuments = () => {
    navigate("/documents");
  };

  const getStatusColor = (status: string) => {
    switch (status) {
      case "completed":
        return "success";
      case "pending":
        return "warning";
      case "processing":
        return "info";
      case "failed":
        return "error";
      default:
        return "default";
    }
  };

  const getStatusLabel = (status: string) => {
    const labels: { [key: string]: string } = {
      completed: "Hoàn thành",
      pending: "Chờ xử lý",
      processing: "Đang xử lý",
      failed: "Thất bại",
    };
    return labels[status] || status;
  };

  if (loading) {
    return (
      <Box
        display="flex"
        justifyContent="center"
        alignItems="center"
        minHeight="100vh"
      >
        <CircularProgress />
      </Box>
    );
  }

  return (
    <Box>
      <AppBar position="static">
        <Toolbar sx={{ flexWrap: "wrap", gap: 1, py: { xs: 1, sm: 0 } }}>
          <Typography variant="h6" sx={{ flexGrow: 1, fontSize: { xs: "0.95rem", sm: "1.25rem" } }}>
            Hệ Thống Xử Lý Hóa Đơn
          </Typography>
          <Typography variant="body2" sx={{ mr: 1, display: { xs: "none", md: "block" } }}>
            {user?.name} ({user?.email})
          </Typography>
          <Button color="inherit" size="small" onClick={handleLogout}>
            Đăng Xuất
          </Button>
        </Toolbar>
      </AppBar>

      <Container maxWidth="lg" sx={{ py: { xs: 2, sm: 4 }, px: { xs: 1.5, sm: 3 } }}>
        {error && (
          <Alert severity="error" sx={{ mb: 3 }}>
            {error}
          </Alert>
        )}

        <Box mb={4} display="flex" flexWrap="wrap" gap={1.5}>
          <Button variant="contained" size="small" onClick={handleUpload}>
            ⬆ Tải Lên Tài Liệu
          </Button>
          <Button variant="outlined" size="small" onClick={handleViewDocuments}>
            📄 Xem Tất Cả Tài Liệu
          </Button>
          {(user?.role === "ADMIN" || user?.role === "SUPER_ADMIN") && (
            <Button
              variant="contained"
              color="error"
              size="small"
              onClick={() => navigate("/admin")}
            >
              👨‍💼 Admin Panel
            </Button>
          )}
        </Box>

        <Grid container spacing={3} mb={4}>
          <Grid item xs={12} sm={6} md={3}>
            <Card
              sx={{
                background: "linear-gradient(135deg, #667eea 0%, #764ba2 100%)",
                color: "white",
              }}
            >
              <CardContent>
                <Typography color="inherit" gutterBottom>
                  Tổng Cộng
                </Typography>
                <Typography variant="h4">
                  {stats?.totalDocuments || 0}
                </Typography>
              </CardContent>
            </Card>
          </Grid>

          <Grid item xs={12} sm={6} md={3}>
            <Card
              sx={{
                background: "linear-gradient(135deg, #f093fb 0%, #f5576c 100%)",
                color: "white",
              }}
            >
              <CardContent>
                <Typography color="inherit" gutterBottom>
                  Chờ Xử Lý
                </Typography>
                <Typography variant="h4">
                  {stats?.pendingDocuments || 0}
                </Typography>
              </CardContent>
            </Card>
          </Grid>

          <Grid item xs={12} sm={6} md={3}>
            <Card
              sx={{
                background: "linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)",
                color: "white",
              }}
            >
              <CardContent>
                <Typography color="inherit" gutterBottom>
                  Hoàn Thành
                </Typography>
                <Typography variant="h4">
                  {stats?.completedDocuments || 0}
                </Typography>
              </CardContent>
            </Card>
          </Grid>

          <Grid item xs={12} sm={6} md={3}>
            <Card
              sx={{
                background: "linear-gradient(135deg, #fa709a 0%, #fee140 100%)",
                color: "white",
              }}
            >
              <CardContent>
                <Typography color="inherit" gutterBottom>
                  Tỉ Lệ Thành Công
                </Typography>
                <Typography variant="h4">
                  {(stats?.successRate || 0).toFixed(1)}%
                </Typography>
              </CardContent>
            </Card>
          </Grid>
        </Grid>

        <Card>
          <CardContent>
            <Typography variant="h6" gutterBottom sx={{ fontWeight: "bold" }}>
              Tài Liệu Gần Đây
            </Typography>
            <TableContainer sx={{ overflowX: "auto" }}>
              <Table sx={{ minWidth: 500 }}>
                <TableHead>
                  <TableRow sx={{ backgroundColor: "#f5f5f5" }}>
                    <TableCell>Tên File</TableCell>
                    <TableCell sx={{ display: { xs: "none", sm: "table-cell" } }}>Công Ty</TableCell>
                    <TableCell sx={{ display: { xs: "none", md: "table-cell" } }}>Loại</TableCell>
                    <TableCell>Trạng Thái</TableCell>
                    <TableCell sx={{ display: { xs: "none", sm: "table-cell" } }}>Ngày Tải Lên</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {documents.length > 0 ? (
                    documents.map((doc) => (
                      <TableRow key={doc.id} hover>
                        <TableCell sx={{ maxWidth: 160, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{doc.fileName}</TableCell>
                        <TableCell sx={{ display: { xs: "none", sm: "table-cell" } }}>{doc.companyName}</TableCell>
                        <TableCell sx={{ display: { xs: "none", md: "table-cell" } }}>{doc.documentTypeName}</TableCell>
                        <TableCell>
                          <Chip
                            label={getStatusLabel(doc.status)}
                            color={getStatusColor(doc.status) as any}
                            size="small"
                          />
                        </TableCell>
                        <TableCell sx={{ display: { xs: "none", sm: "table-cell" }, whiteSpace: "nowrap" }}>
                          {doc.uploadedAt &&
                          !isNaN(new Date(doc.uploadedAt).getTime())
                            ? format(
                                new Date(doc.uploadedAt),
                                "dd/MM/yyyy HH:mm",
                              )
                            : "-"}
                        </TableCell>
                      </TableRow>
                    ))
                  ) : (
                    <TableRow>
                      <TableCell colSpan={5} align="center" sx={{ py: 3 }}>
                        Chưa có tài liệu nào
                      </TableCell>
                    </TableRow>
                  )}
                </TableBody>
              </Table>
            </TableContainer>
            {documents.length > 0 && (
              <Box mt={2} textAlign="center">
                <Button onClick={handleViewDocuments}>Xem Tất Cả →</Button>
              </Box>
            )}
          </CardContent>
        </Card>
      </Container>
    </Box>
  );
};

export default DashboardPage;
