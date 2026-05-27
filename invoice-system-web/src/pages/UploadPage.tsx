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
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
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
      setSelectedFile(event.target.files[0]);
    }
  };

  const handleUpload = async () => {
    if (!selectedFile || !selectedCompany || !selectedDocumentType) {
      setMessageType("error");
      setMessage("Please select file, company and document type");
      return;
    }

    setLoading(true);
    try {
      await documentService.uploadDocument(
        selectedFile,
        parseInt(selectedCompany),
        parseInt(selectedDocumentType),
      );
      setMessageType("success");
      setMessage("Document uploaded successfully");
      setSelectedFile(null);
      setSelectedCompany("");
      setSelectedDocumentType("");
      // Optionally navigate to documents page after a delay
      setTimeout(() => navigate("/documents"), 2000);
    } catch (error) {
      console.error("Upload failed:", error);
      setMessageType("error");
      setMessage(
        "Upload failed: " +
          (error instanceof Error ? error.message : "Unknown error"),
      );
    } finally {
      setLoading(false);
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
                Select File
              </Typography>
              <input
                type="file"
                onChange={handleFileChange}
                accept=".pdf,.jpg,.png,.xlsx,.csv"
              />
              {selectedFile && (
                <Typography variant="body2" color="success.main">
                  Selected: {selectedFile.name}
                </Typography>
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
