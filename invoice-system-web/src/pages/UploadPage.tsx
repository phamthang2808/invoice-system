import { authService } from "@/services/authService";
import { useAuthStore } from "@/services/authStore";
import { companyService } from "@/services/companyService";
import { documentService } from "@/services/documentService";
import { documentTypeService } from "@/services/documentTypeService";
import { Company, DocumentType } from "@/types";
import {
  Alert,
  AppBar,
  Box,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Container,
  TextField,
  Toolbar,
  Typography,
} from "@mui/material";
import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";

const UploadPage: React.FC = () => {
  const navigate = useNavigate();
  const { user, logout } = useAuthStore();
  const [companies, setCompanies] = useState<Company[]>([]);
  const [documentTypes, setDocumentTypes] = useState<DocumentType[]>([]);
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [uploadProgress, setUploadProgress] = useState<{ [key: string]: string }>({});
  const [selectedCompany, setSelectedCompany] = useState<string>("");
  const [selectedDocumentType, setSelectedDocumentType] = useState<string>("");
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState<"success" | "error">(
    "success",
  );

  useEffect(() => {
    loadCompanies();
    loadDocumentTypes();
  }, []);

  const loadCompanies = async () => {
    try {
      const data = await companyService.getAllCompanies();
      setCompanies(data);
    } catch (error) {
      console.error("Failed to load companies:", error);
      setMessage("Failed to load companies");
      setMessageType("error");
    }
  };

  const loadDocumentTypes = async () => {
    try {
      const data = await documentTypeService.getAllDocumentTypes();
      setDocumentTypes(data);
    } catch (error) {
      console.error("Failed to load document types:", error);
      setMessage("Failed to load document types");
      setMessageType("error");
    }
  };

  const handleFileChange = (event: React.ChangeEvent<HTMLInputElement>) => {
    if (event.target.files) {
      setSelectedFiles(Array.from(event.target.files));
      setUploadProgress({});
      setMessage("");
    }
  };

  const handleUpload = async () => {
    if (selectedFiles.length === 0 || !selectedCompany || !selectedDocumentType) {
      setMessageType("error");
      setMessage("Vui lòng chọn file, công ty và loại tài liệu");
      return;
    }

    setLoading(true);
    let successCount = 0;
    const progress = { ...uploadProgress };
    
    for (const file of selectedFiles) {
      progress[file.name] = "⏳ Đang tải...";
      setUploadProgress({ ...progress });
    }

    for (const file of selectedFiles) {
      try {
        await documentService.uploadDocument(
          file,
          parseInt(selectedCompany),
          parseInt(selectedDocumentType),
        );
        progress[file.name] = "✅ Thành công";
        setUploadProgress({ ...progress });
        successCount++;
      } catch (error) {
        console.error("Upload failed for " + file.name + ":", error);
        progress[file.name] = "❌ Lỗi";
        setUploadProgress({ ...progress });
      }
    }
    
    setLoading(false);

    if (successCount === selectedFiles.length) {
      setMessageType("success");
      setMessage("Tất cả tài liệu đã tải lên thành công!");
      setTimeout(() => navigate("/documents"), 2000);
    } else {
      setMessageType("error");
      setMessage(`Tải lên hoàn tất: ${successCount}/${selectedFiles.length} thành công.`);
    }
  };

  const handleLogout = () => {
    authService.logout();
    logout();
    navigate("/login");
  };

  const handleBack = () => {
    navigate("/dashboard");
  };

  return (
    <Box>
      <AppBar position="static">
        <Toolbar sx={{ flexWrap: "wrap", gap: 1, py: { xs: 1, sm: 0 } }}>
          <Typography variant="h6" sx={{ flexGrow: 1, fontSize: { xs: "0.95rem", sm: "1.25rem" } }}>
            Tải lên Tài Liệu
          </Typography>
          <Typography variant="body2" sx={{ mr: 1, display: { xs: "none", md: "block" } }}>
            {user?.email}
          </Typography>
          <Button color="inherit" size="small" onClick={handleLogout}>
            Đăng xuất
          </Button>
        </Toolbar>
      </AppBar>

      <Container maxWidth="md" sx={{ py: { xs: 2, sm: 4 }, px: { xs: 1.5, sm: 3 } }}>
        <Card>
          <CardContent>
            <Box mb={3}>
              <Button onClick={handleBack}>← Back</Button>
            </Box>

            {message && (
              <Alert severity={messageType} sx={{ mb: 2 }}>
                {message}
              </Alert>
            )}

            <Box mb={3}>
              <Typography variant="subtitle1" gutterBottom>
                Select Files
              </Typography>
              <input
                type="file"
                multiple
                onChange={handleFileChange}
                accept=".pdf,.jpg,.png,.xlsx,.csv"
              />
              {selectedFiles.length > 0 && (
                <Box sx={{ mt: 2, maxHeight: 150, overflow: "auto" }}>
                  <Typography variant="body2" sx={{ fontWeight: "bold" }}>
                    Selected files ({selectedFiles.length}):
                  </Typography>
                  {selectedFiles.map((f, i) => (
                    <Typography key={i} variant="body2" color="textSecondary" sx={{ display: 'flex', justifyContent: 'space-between' }}>
                      <span>{f.name}</span>
                      <span>{uploadProgress[f.name] || ""}</span>
                    </Typography>
                  ))}
                </Box>
              )}
            </Box>

            <Box mb={3}>
              <Typography variant="body2" sx={{ mb: 1, fontWeight: 500 }}>
                Company
              </Typography>
              <TextField
                select
                value={selectedCompany}
                onChange={(e) => setSelectedCompany(e.target.value)}
                fullWidth
                variant="outlined"
                size="small"
                SelectProps={{
                  native: true,
                  displayEmpty: true,
                }}
              >
                <option value="">Choose a company</option>
                {companies.map((company) => (
                  <option key={company.id} value={company.id}>
                    {company.name}
                  </option>
                ))}
              </TextField>
            </Box>

            <Box mb={3}>
              <Typography variant="body2" sx={{ mb: 1, fontWeight: 500 }}>
                Document Type
              </Typography>
              <TextField
                select
                value={selectedDocumentType}
                onChange={(e) => setSelectedDocumentType(e.target.value)}
                fullWidth
                variant="outlined"
                size="small"
                SelectProps={{
                  native: true,
                  displayEmpty: true,
                }}
              >
                <option value="">Choose document type</option>
                {documentTypes.map((docType) => (
                  <option key={docType.id} value={docType.id}>
                    {docType.name}
                  </option>
                ))}
              </TextField>
            </Box>

            <Button
              variant="contained"
              onClick={handleUpload}
              disabled={loading}
              fullWidth
            >
              {loading ? <CircularProgress size={24} /> : "Upload"}
            </Button>
          </CardContent>
        </Card>
      </Container>
    </Box>
  );
};

export default UploadPage;
