package com.accounting.services;

import java.util.List;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import com.accounting.entities.CompanyEntity;
import com.accounting.models.dto.CompanyDTO;
import com.accounting.models.request.CreateCompanyRequest;
import com.accounting.models.request.UpdateCompanyRequest;
import com.accounting.repositories.CompanyRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyService {
    private final CompanyRepository companyRepository;
    private final ModelMapper modelMapper;

    public CompanyDTO createCompany(CreateCompanyRequest request) {
        CompanyEntity company = modelMapper.map(request, CompanyEntity.class);
        company.setActive(true);
        company = companyRepository.save(company);
        log.info("Company created: {}", company.getCode());
        return modelMapper.map(company, CompanyDTO.class);
    }

    public List<CompanyDTO> getAllActiveCompanies() {
        return companyRepository.findByActiveTrue().stream()
                .map(company -> modelMapper.map(company, CompanyDTO.class))
                .collect(Collectors.toList());
    }

    public CompanyDTO getCompanyById(Long id) {
        CompanyEntity company = companyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        return modelMapper.map(company, CompanyDTO.class);
    }

    public CompanyDTO updateCompany(Long id, UpdateCompanyRequest request) {
        CompanyEntity company = companyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        
        // Update only the fields that are provided
        modelMapper.map(request, company);
        
        company = companyRepository.save(company);
        log.info("Company updated: {}", id);
        return modelMapper.map(company, CompanyDTO.class);
    }

    public void deleteCompany(Long id) {
        CompanyEntity company = companyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        company.setActive(false);
        companyRepository.save(company);
    }
}
