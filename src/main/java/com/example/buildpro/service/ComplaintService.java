package com.example.buildpro.service;


import com.example.buildpro.model.Complaint;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.ComplaintRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;

    public ComplaintService(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    public Complaint submitComplaint(User user, Order order, Product product, String issueType, String description) {
        Complaint complaint = new Complaint();
        complaint.setUser(user);
        complaint.setOrder(order);
        complaint.setProduct(product);
        complaint.setIssueType(issueType);
        complaint.setDescription(description);
        Complaint saved = complaintRepository.save(complaint);
        log.info("Log_ID: {}, Complaint : {}, message: {}", "ComplaintService201", saved.getId(), "Complaint_Submitted_Successfully");
        return saved;
    }

    public List<Complaint> getComplaintsByUser(User user) {
        Long userId = user != null ? user.getId() : null;
        List<Complaint> complaints = complaintRepository.findByUser(user);
        log.info("Log_ID: {}, User : {}, message: {}", "ComplaintService200", userId, "User_Complaints_Retrieved_Count_" + complaints.size());
        return complaints;
    }

    public List<Complaint> getComplaintsByOrder(Order order) {
        Long orderId = order != null ? order.getId() : null;
        List<Complaint> complaints = complaintRepository.findByOrder(order);
        log.info("Log_ID: {}, Order : {}, message: {}", "ComplaintService200", orderId, "Order_Complaints_Retrieved_Count_" + complaints.size());
        return complaints;
    }

    public Optional<Complaint> getComplaintById(Long id) {
        Optional<Complaint> complaintOpt = complaintRepository.findById(id);
        if (complaintOpt.isEmpty()) {
            log.warn("Log_ID: {}, Complaint : {}, message: {}", "ComplaintService404", id, "Complaint_Not_Found");
        } else {
            log.info("Log_ID: {}, Complaint : {}, message: {}", "ComplaintService200", id, "Complaint_Retrieved");
        }
        return complaintOpt;
    }

    public void updateComplaint(Complaint complaint) {
        Complaint saved = complaintRepository.save(complaint);
        log.info("Log_ID: {}, Complaint : {}, message: {}", "ComplaintService200", saved.getId(), "Complaint_Updated_Successfully");
    }


}
