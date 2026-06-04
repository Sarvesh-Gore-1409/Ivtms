package com.ivtms.controller;

import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/vehicles/search")
public class VehicleSearchController {

    private static final Logger log = LoggerFactory.getLogger(VehicleSearchController.class);

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping
    public String searchVehicles(
            @RequestParam(value = "registrationNumber", required = false) String reg,
            @RequestParam(value = "chassisNumber", required = false) String chassis,
            @RequestParam(value = "ownerName", required = false) String owner,
            @RequestParam(value = "status", required = false) String status,
            Model model,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        model.addAttribute("user", currentUser);

        // Perform dynamic query
        List<Vehicle> searchResults = vehicleRepository.searchVehicles(
                reg != null ? reg.trim() : null,
                chassis != null ? chassis.trim() : null,
                owner != null ? owner.trim() : null,
                status != null ? status.trim() : null
        );

        model.addAttribute("vehicles", searchResults);
        model.addAttribute("reg", reg);
        model.addAttribute("chassis", chassis);
        model.addAttribute("ownerName", owner);
        model.addAttribute("status", status);

        return "vehicle-search";
    }
}
