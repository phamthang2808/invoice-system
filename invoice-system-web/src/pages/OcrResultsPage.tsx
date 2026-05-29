import apiClient from "@/services/apiClient";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import EditIcon from "@mui/icons-material/Edit";
import ErrorIcon from "@mui/icons-material/Error";
import PendingIcon from "@mui/icons-material/Pending";
import RefreshIcon from "@mui/icons-material/Refresh";
import ZoomInIcon from "@mui/icons-material/ZoomIn";
import ZoomOutIcon from "@mui/icons-material/ZoomOut";
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Container,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Grid,
  LinearProgress,
  Paper,
  Slider,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from "@mui/material";
import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";

interface WordAnnotation {
  text: string;
  confidence: number;
  boundingBox: { x: number; y: number; width: number; height: number };
  fieldType?: string;
}

interface OcrResult {
  id: string;
  documentId?: number;
  fileName?: string;
  fullText?: string;
  extractedFields: Record<string, string>;
  wordAnnotations?: WordAnnotation[];
  confidence?: number;
  status: string;
  errorMessage?: string;
  provider?: string;
  imageUrl?: string;
  extractedAt?: string;
  approvedAt?: string;
}

const FIELD_LABELS: Record<string, string> = {
  invoiceNumber: "Số hóa đơn",
  invoiceDate: "Ngày hóa đơn",
  vendorName: "Nhà cung cấp",
  buyerName: "Đơn vị mua",
  taxId: "Mã số thuế",
  subTotal: "Tiền trước thuế",
  totalAmount: "Tổng tiền",
  vat: "Thuế GTGT",
  currency: "Tiền tệ",
  dueDate: "Ngày đến hạn",
  description: "Mô tả",
};

const FIELD_COLORS: Record<string, string> = {
  invoiceNumber: "#FF6B6B",
  invoiceDate: "#4ECDC4",
  vendorName: "#45B7D1",
  buyerName: "#96CEB4",
  taxId: "#FFEAA7",
  subTotal: "#FFB6C1",
  totalAmount: "#DDA0DD",
  vat: "#98D8C8",
  currency: "#F7DC6F",
};

const OcrResultsPage = () => {
  const { resultId, documentId } = useParams<{
    resultId?: string;
    documentId?: string;
  }>();
  const navigate = useNavigate();

  const [data, setData] = useState<OcrResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editingField, setEditingField] = useState<string | null>(null);
  const [editValue, setEditValue] = useState("");
  const [dialogOpen, setDialogOpen] = useState(false);
  const [hoveredField, setHoveredField] = useState<string | null>(null);
  const [imageLoaded, setImageLoaded] = useState(false);
  const [zoom, setZoom] = useState(100);
  const [activeTab, setActiveTab] = useState<"fields" | "raw">("fields");
  const [objectUrl, setObjectUrl] = useState<string | null>(null);

  const canvasRef = useRef<HTMLCanvasElement>(null);
  const imgRef = useRef<HTMLImageElement>(null);

  useEffect(() => {
    loadData();
  }, [resultId, documentId]);

  useEffect(() => {
    if (imageLoaded && data?.wordAnnotations) {
      drawBoundingBoxes();
    }
  }, [imageLoaded, data, hoveredField, zoom]);

  useEffect(() => {
    if (!data?.imageUrl) {
      setObjectUrl(null);
      return;
    }
    if (data.imageUrl.startsWith("http")) {
      setObjectUrl(data.imageUrl);
      return;
    }
    
    let url: string;
    const fetchImage = async () => {
      try {
        const path = data.imageUrl?.startsWith('/api/') ? data.imageUrl.substring(4) : (data.imageUrl || '');
        const response = await apiClient.get(path, { responseType: 'blob' });
        url = URL.createObjectURL(response.data);
        setObjectUrl(url);
      } catch (err) {
        console.error("Failed to load image", err);
      }
    };
    
    fetchImage();
    
    return () => {
      if (url) URL.revokeObjectURL(url);
    };
  }, [data?.imageUrl]);

  const loadData = async () => {
    try {
      setLoading(true);
      setError(null);
      let response;
      if (resultId) {
        // Route /ocr/result/:resultId — load trực tiếp
        response = await apiClient.get(`/ocr/result/${resultId}`);
        setData(response.data.data || response.data);
      } else if (documentId) {
        // Route /ocr/document/:documentId — thử load latest, nếu chưa có thì extract
        try {
          response = await apiClient.get(`/ocr/document/${documentId}/latest`);
          setData(response.data.data || response.data);
        } catch (latestErr: any) {
          if (latestErr.response?.status === 404 || latestErr.response?.status === 400) {
            // Chưa có kết quả OCR → tự động trigger extract
            const extractRes = await apiClient.post(`/ocr/extract/${documentId}`);
            setData(extractRes.data.data || extractRes.data);
          } else {
            throw latestErr;
          }
        }
      } else {
        setError("Không tìm thấy ID tài liệu. Vui lòng quay lại và thử lại.");
        return;
      }
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || "Lỗi tải dữ liệu OCR");
    } finally {
      setLoading(false);
    }
  };

  const drawBoundingBoxes = () => {
    const canvas = canvasRef.current;
    const img = imgRef.current;
    if (!canvas || !img || !data?.wordAnnotations) return;

    canvas.width = img.clientWidth;
    canvas.height = img.clientHeight;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    ctx.clearRect(0, 0, canvas.width, canvas.height);

    data.wordAnnotations.forEach((word) => {
      const bbox = word.boundingBox;
      if (!bbox || (bbox.width === 0 && bbox.height === 0)) return;

      const x = bbox.x * canvas.width;
      const y = bbox.y * canvas.height;
      const w = bbox.width * canvas.width;
      const h = bbox.height * canvas.height;

      const isHovered = hoveredField && word.fieldType === hoveredField;
      const color = word.fieldType
        ? FIELD_COLORS[word.fieldType] || "#667eea"
        : "#667eea";

      ctx.strokeStyle = color;
      ctx.lineWidth = isHovered ? 3 : 1.5;
      ctx.strokeRect(x, y, w, h);
      ctx.fillStyle = isHovered
        ? color + "40"
        : color + "18";
      ctx.fillRect(x, y, w, h);

      // Confidence color indicator
      if (word.confidence < 0.7) {
        ctx.strokeStyle = "#FF6B6B";
        ctx.setLineDash([3, 3]);
        ctx.strokeRect(x, y, w, h);
        ctx.setLineDash([]);
      }
    });
  };

  const handleApprove = async () => {
    if (!data) return;
    try {
      await apiClient.put(`/ocr/result/${data.id}/approve`);
      setData({ ...data, status: "approved" });
    } catch (err: any) {
      setError(err.message);
    }
  };

  const handleRerun = async () => {
    if (!data?.documentId) return;
    try {
      setLoading(true);
      const response = await apiClient.post(`/ocr/extract/${data.documentId}`);
      setData(response.data.data);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleEditField = (fieldName: string, currentValue: string) => {
    setEditingField(fieldName);
    setEditValue(currentValue);
    setDialogOpen(true);
  };

  const handleSaveField = async () => {
    if (!data || !editingField) return;
    try {
      await apiClient.put(`/ocr/result/${data.id}/correct/${editingField}`, {
        correctedValue: editValue,
      });
      setData({
        ...data,
        extractedFields: { ...data.extractedFields, [editingField]: editValue },
      });
      setDialogOpen(false);
    } catch (err: any) {
      setError(err.message);
    }
  };

  const getConfidenceColor = (conf?: number) => {
    if (!conf) return "#999";
    if (conf >= 0.9) return "#27ae60";
    if (conf >= 0.7) return "#f39c12";
    return "#e74c3c";
  };

  const getStatusIcon = (status: string) => {
    if (status === "approved" || status === "completed")
      return <CheckCircleIcon sx={{ color: "#27ae60", mr: 1 }} />;
    if (status === "failed") return <ErrorIcon sx={{ color: "#e74c3c", mr: 1 }} />;
    return <PendingIcon sx={{ color: "#f39c12", mr: 1 }} />;
  };

  const parseMoney = (val: string | undefined) => {
    if (!val) return 0;
    let clean = val.replace(/[^\d.,-]/g, '');
    const lastComma = clean.lastIndexOf(',');
    const lastDot = clean.lastIndexOf('.');
    if (lastComma > -1 && lastDot > -1) {
       if (lastComma > lastDot) clean = clean.replace(/\./g, '').replace(',', '.');
       else clean = clean.replace(/,/g, '');
    } else if (lastComma > -1) {
       if (clean.length - lastComma === 4) clean = clean.replace(/,/g, '');
       else clean = clean.replace(',', '.');
    }
    return parseFloat(clean) || 0;
  };

  const fields = data?.extractedFields || {};
  const hasLogicError = () => {
    if (!fields.totalAmount || (!fields.subTotal && !fields.vat)) return false;
    const total = parseMoney(fields.totalAmount);
    const sub = parseMoney(fields.subTotal);
    const vat = parseMoney(fields.vat);
    if (sub === 0 && vat === 0) return false;
    
    // Allow 1 unit tolerance for rounding
    return Math.abs(total - (sub + vat)) > 1;
  };

  if (loading)
    return (
      <Box
        sx={{
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          justifyContent: "center",
          minHeight: "60vh",
          gap: 3,
        }}
      >
        <CircularProgress size={64} thickness={4} />
        <Box sx={{ textAlign: "center" }}>
          <Typography variant="h6" fontWeight={600} gutterBottom>
            Đang xử lý OCR...
          </Typography>
          <Typography variant="body2" color="text.secondary">
            OpenAI đang phân tích hóa đơn của bạn
          </Typography>
        </Box>
      </Box>
    );

  if (error)
    return (
      <Container maxWidth="lg" sx={{ py: 4 }}>
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
        <Button onClick={loadData} variant="outlined">
          Thử lại
        </Button>
      </Container>
    );

  if (!data)
    return (
      <Container maxWidth="lg" sx={{ py: 4 }}>
        <Typography color="error">Không tìm thấy kết quả OCR</Typography>
      </Container>
    );

  const confidence = (data.confidence || 0) * 100;
  const isLogicErr = hasLogicError();

  return (
    <Container maxWidth="xl" sx={{ py: { xs: 2, sm: 3 }, px: { xs: 1.5, sm: 3 } }}>
      {/* ── Header ── */}
      <Box sx={{ display: "flex", alignItems: "flex-start", gap: 1, mb: 3, flexWrap: "wrap" }}>
        {getStatusIcon(data.status)}
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Typography variant="h5" fontWeight={700} sx={{ fontSize: { xs: "1.1rem", sm: "1.5rem" }, wordBreak: "break-word" }}>
            {data.fileName || "Kết quả OCR"}
          </Typography>
          <Typography variant="body2" color="text.secondary" sx={{ fontSize: { xs: "0.7rem", sm: "0.875rem" } }}>
            Provider: {data.provider || "openai"} &nbsp;|&nbsp;
            {data.extractedAt
              ? new Date(data.extractedAt).toLocaleString("vi-VN")
              : "—"}
          </Typography>
        </Box>
        <Box sx={{ display: "flex", flexWrap: "wrap", gap: 1, alignItems: "center" }}>
          <Chip
            label={data.status?.toUpperCase()}
            color={
              data.status === "approved"
                ? "success"
                : data.status === "failed"
                ? "error"
                : "warning"
            }
            size="small"
          />
          {data.status !== "approved" && (
            <Button
              variant="contained"
              color="success"
              size="small"
              onClick={handleApprove}
              disabled={isLogicErr}
              startIcon={<CheckCircleIcon />}
            >
              Phê duyệt
            </Button>
          )}
          <Button
            variant="outlined"
            size="small"
            startIcon={<RefreshIcon />}
            onClick={handleRerun}
          >
            Re-run
          </Button>
          <Button variant="outlined" size="small" onClick={() => navigate(-1)}>
            Quay lại
          </Button>
        </Box>
      </Box>

      {/* ── Logic Validation Warning ── */}
      {isLogicErr && (
        <Alert severity="warning" sx={{ mb: 3 }}>
          <strong>Cảnh báo Logic:</strong> Tiền trước thuế ({fields.subTotal}) + Tiền thuế ({fields.vat}) không khớp với Tổng tiền ({fields.totalAmount}). Vui lòng sửa lại bằng tay cho đúng trước khi Phê duyệt!
        </Alert>
      )}

      {/* ── Confidence Bar ── */}
      <Paper sx={{ p: { xs: 1.5, sm: 2 }, mb: 3 }}>
        <Box sx={{ display: "flex", alignItems: "center", gap: { xs: 1, sm: 2 }, flexWrap: "wrap" }}>
          <Typography variant="body2" fontWeight={600} sx={{ minWidth: { xs: 90, sm: 120 }, fontSize: { xs: "0.75rem", sm: "0.875rem" } }}>
            Độ tin cậy OCR:
          </Typography>
          <Box sx={{ flex: 1, minWidth: 80 }}>
            <LinearProgress
              variant="determinate"
              value={confidence}
              sx={{
                height: 10,
                borderRadius: 5,
                backgroundColor: "#eee",
                "& .MuiLinearProgress-bar": {
                  backgroundColor: getConfidenceColor(data.confidence),
                  borderRadius: 5,
                },
              }}
            />
          </Box>
          <Typography
            fontWeight={700}
            sx={{ color: getConfidenceColor(data.confidence), minWidth: 50, fontSize: { xs: "0.85rem", sm: "1rem" } }}
          >
            {confidence.toFixed(1)}%
          </Typography>
        </Box>
      </Paper>

      {/* ── Main Content: Image + Results ── */}
      <Grid container spacing={{ xs: 2, sm: 3 }}>
        {/* Left: Image Viewer with Bbox Overlay */}
        <Grid item xs={12} md={7}>
          <Paper sx={{ p: 2 }}>
            <Box sx={{ display: "flex", alignItems: "center", gap: 1, mb: 1 }}>
              <Typography variant="subtitle1" fontWeight={600}>
                📄 Hóa đơn gốc
              </Typography>
              <Box sx={{ ml: "auto", display: "flex", alignItems: "center", gap: 1 }}>
                <ZoomOutIcon
                  sx={{ cursor: "pointer", color: "text.secondary" }}
                  onClick={() => setZoom((z) => Math.max(50, z - 10))}
                />
                <Slider
                  value={zoom}
                  min={50}
                  max={200}
                  onChange={(_, v) => setZoom(v as number)}
                  sx={{ width: 100 }}
                />
                <ZoomInIcon
                  sx={{ cursor: "pointer", color: "text.secondary" }}
                  onClick={() => setZoom((z) => Math.min(200, z + 10))}
                />
                <Typography variant="caption">{zoom}%</Typography>
              </Box>
            </Box>

            <Box
              sx={{
                position: "relative",
                overflow: "auto",
                maxHeight: 600,
                bgcolor: "#f5f5f5",
                borderRadius: 1,
                border: "1px solid #ddd",
              }}
            >
              {objectUrl ? (
                (data.imageUrl?.toLowerCase().endsWith(".pdf") || data.fileName?.toLowerCase().endsWith(".pdf")) ? (
                  <Box sx={{ width: "100%", height: "600px", display: "block" }}>
                    <object data={objectUrl} type="application/pdf" width="100%" height="100%">
                      <Typography sx={{ p: 2, textAlign: "center" }}>
                        Trình duyệt không hỗ trợ xem PDF trực tiếp. <a href={objectUrl} target="_blank" rel="noreferrer">Nhấn vào đây để xem</a>
                      </Typography>
                    </object>
                  </Box>
                ) : (
                  <>
                    <img
                      ref={imgRef}
                      src={objectUrl}
                      alt="Invoice"
                      style={{
                        width: `${zoom}%`,
                        display: "block",
                        userSelect: "none",
                      }}
                      onLoad={() => setImageLoaded(true)}
                      onError={() => setImageLoaded(false)}
                    />
                    <canvas
                      ref={canvasRef}
                      style={{
                        position: "absolute",
                        top: 0,
                        left: 0,
                        pointerEvents: "none",
                        width: `${zoom}%`,
                      }}
                    />
                  </>
                )
              ) : (
                <Box
                  sx={{
                    p: 4,
                    textAlign: "center",
                    color: "text.secondary",
                  }}
                >
                  <Typography variant="body1" sx={{ mb: 1 }}>
                    📋 Không có ảnh preview
                  </Typography>
                  <Typography variant="body2">
                    Bounding boxes sẽ hiển thị khi có ảnh hóa đơn
                  </Typography>
                </Box>
              )}
            </Box>

            {/* Legend */}
            {data.wordAnnotations && data.wordAnnotations.length > 0 && (
              <Box sx={{ mt: 1, display: "flex", flexWrap: "wrap", gap: 1 }}>
                {Object.entries(FIELD_COLORS).map(([field, color]) => (
                  <Chip
                    key={field}
                    label={FIELD_LABELS[field] || field}
                    size="small"
                    sx={{
                      bgcolor: color + "33",
                      borderColor: color,
                      border: "1px solid",
                      fontSize: 11,
                    }}
                  />
                ))}
              </Box>
            )}
          </Paper>
        </Grid>

        {/* Right: Extracted Data */}
        <Grid item xs={12} md={5}>
          <Paper sx={{ p: 2, height: "100%" }}>
            {/* Tabs */}
            <Box sx={{ display: "flex", gap: 1, mb: 2 }}>
              <Button
                size="small"
                variant={activeTab === "fields" ? "contained" : "outlined"}
                onClick={() => setActiveTab("fields")}
              >
                Trường dữ liệu
              </Button>
              <Button
                size="small"
                variant={activeTab === "raw" ? "contained" : "outlined"}
                onClick={() => setActiveTab("raw")}
              >
                Raw Text
              </Button>
            </Box>

            {activeTab === "fields" ? (
              <>
                <Typography variant="subtitle2" color="text.secondary" mb={1}>
                  {Object.keys(fields).length} trường được trích xuất
                </Typography>
                <TableContainer sx={{ maxHeight: 520, overflow: "auto" }}>
                  <Table size="small" stickyHeader sx={{ minWidth: 300 }}>
                    <TableHead>
                      <TableRow>
                        <TableCell sx={{ fontWeight: 700, bgcolor: "#f8f9fa" }}>
                          Trường
                        </TableCell>
                        <TableCell sx={{ fontWeight: 700, bgcolor: "#f8f9fa" }}>
                          Giá trị
                        </TableCell>
                        <TableCell
                          align="center"
                          sx={{ fontWeight: 700, bgcolor: "#f8f9fa" }}
                        >
                          Sửa
                        </TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {Object.entries(fields).map(([key, value]) => (
                        <TableRow
                          key={key}
                          hover
                          onMouseEnter={() => setHoveredField(key)}
                          onMouseLeave={() => setHoveredField(null)}
                          sx={{
                            cursor: "pointer",
                            bgcolor:
                              hoveredField === key ? "#f0f4ff" : "transparent",
                            transition: "background 0.15s",
                          }}
                        >
                          <TableCell>
                            <Box sx={{ display: "flex", alignItems: "center", gap: 0.5 }}>
                              {FIELD_COLORS[key] && (
                                <Box
                                  sx={{
                                    width: 10,
                                    height: 10,
                                    borderRadius: "50%",
                                    bgcolor: FIELD_COLORS[key],
                                    flexShrink: 0,
                                  }}
                                />
                              )}
                              <Typography variant="body2" fontWeight={500}>
                                {FIELD_LABELS[key] || key}
                              </Typography>
                            </Box>
                          </TableCell>
                          <TableCell>
                            <Typography variant="body2">{value}</Typography>
                          </TableCell>
                          <TableCell align="center">
                            <Tooltip title="Chỉnh sửa">
                              <EditIcon
                                sx={{
                                  fontSize: 16,
                                  cursor: "pointer",
                                  color: "text.secondary",
                                  "&:hover": { color: "primary.main" },
                                }}
                                onClick={() => handleEditField(key, value)}
                              />
                            </Tooltip>
                          </TableCell>
                        </TableRow>
                      ))}
                      {Object.keys(fields).length === 0 && (
                        <TableRow>
                          <TableCell colSpan={3} align="center" sx={{ py: 3 }}>
                            <Typography color="text.secondary">
                              Không trích xuất được trường nào
                            </Typography>
                          </TableCell>
                        </TableRow>
                      )}
                    </TableBody>
                  </Table>
                </TableContainer>
              </>
            ) : (
              <Box
                sx={{
                  bgcolor: "#1e1e1e",
                  borderRadius: 1,
                  p: 2,
                  maxHeight: 540,
                  overflow: "auto",
                  fontFamily: "monospace",
                  fontSize: 12,
                  color: "#d4d4d4",
                  whiteSpace: "pre-wrap",
                  wordBreak: "break-word",
                }}
              >
                {data.fullText || "Không có raw text"}
              </Box>
            )}

            {/* Stats */}
            <Box
              sx={{
                mt: 2,
                pt: 2,
                borderTop: "1px solid #eee",
                display: "flex",
                gap: 3,
              }}
            >
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Từ detect được
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {data.wordAnnotations?.length || 0}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Ký tự
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {data.fullText?.length || 0}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Trạng thái
                </Typography>
                <Typography
                  variant="body2"
                  fontWeight={600}
                  sx={{
                    color:
                      data.status === "approved"
                        ? "success.main"
                        : data.status === "failed"
                        ? "error.main"
                        : "warning.main",
                  }}
                >
                  {data.status}
                </Typography>
              </Box>
            </Box>
          </Paper>
        </Grid>
      </Grid>

      {/* ── Summary Cards ── */}
      <Grid container spacing={2} sx={{ mt: 1 }}>
        {[
          { label: "Số hóa đơn", key: "invoiceNumber", icon: "🧾" },
          { label: "Ngày hóa đơn", key: "invoiceDate", icon: "📅" },
          { label: "Tổng tiền", key: "totalAmount", icon: "💰" },
          { label: "Nhà cung cấp", key: "vendorName", icon: "🏢" },
        ].map(({ label, key, icon }) => (
          <Grid item xs={6} md={3} key={key}>
            <Card sx={{ borderLeft: `4px solid ${FIELD_COLORS[key] || "#667eea"}` }}>
              <CardContent sx={{ py: 1.5, "&:last-child": { pb: 1.5 } }}>
                <Typography variant="caption" color="text.secondary">
                  {icon} {label}
                </Typography>
                <Typography variant="subtitle1" fontWeight={600}>
                  {fields[key] || "—"}
                </Typography>
              </CardContent>
            </Card>
          </Grid>
        ))}
      </Grid>

      {/* ── Edit Dialog ── */}
      <Dialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        maxWidth="sm"
        fullWidth
      >
        <DialogTitle>
          Sửa: {FIELD_LABELS[editingField || ""] || editingField}
        </DialogTitle>
        <DialogContent sx={{ pt: 2 }}>
          <TextField
            fullWidth
            label="Giá trị mới"
            value={editValue}
            onChange={(e) => setEditValue(e.target.value)}
            multiline
            rows={3}
            autoFocus
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialogOpen(false)}>Hủy</Button>
          <Button onClick={handleSaveField} variant="contained">
            Lưu
          </Button>
        </DialogActions>
      </Dialog>
    </Container>
  );
};

export default OcrResultsPage;
