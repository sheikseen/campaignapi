package com.shiel.campaignapi.seeder;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.shiel.campaignapi.entity.Country;
import com.shiel.campaignapi.entity.Role;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.CountryRepository;
import com.shiel.campaignapi.repository.RoleRepository;
import com.shiel.campaignapi.repository.UserRepository;

import java.util.LinkedHashMap;


@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger logger = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final CountryRepository countryRepository;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public DataSeeder(RoleRepository roleRepository, CountryRepository countryRepository, UserRepository userRepository,
            PasswordEncoder passwordEncoder, @Value("${admin.email:}") String adminEmail,
            @Value("${admin.password:}") String adminPassword) {
        this.roleRepository = roleRepository;
        this.countryRepository = countryRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) throws Exception {
        seedRolesAndCountries();
        seedStaffRole();
        seedFirstAdmin();
    }

    /** Newer than the other roles, so databases that have those still need it. */
    private void seedStaffRole() {
        if (roleRepository.findByRoleName("ROLE_STAFF").isEmpty()) {
            roleRepository.save(new Role(null, "ROLE_STAFF", "Checks people in at camps", null, null));
        }
    }

    /** Signup cannot create admins, so the first one comes from ADMIN_EMAIL and ADMIN_PASSWORD. */
    private void seedFirstAdmin() {
        if (adminEmail.isBlank() || adminPassword.isBlank() || userRepository.existsByRoles_RoleName("ROLE_ADMIN")) {
            return;
        }
        if (userRepository.existsByEmail(adminEmail)) {
            // Signup is public, so whoever registered this email may not be the admin.
            logger.warn("No admin was created: ADMIN_EMAIL already belongs to a user.");
            return;
        }
        User admin = new User().setFullName("Administrator").setEmail(adminEmail)
                .setPassword(passwordEncoder.encode(adminPassword)).setPlace("").setPhone("").setGender("")
                .setStatus(User.UserStatus.ACTIVE);
        admin.setRoles(List.of(roleRepository.findByRoleName("ROLE_ADMIN").orElseThrow()));
        userRepository.save(admin);
        logger.info("The first admin account was created.");
    }

    private void seedRolesAndCountries() {
    	if (roleRepository.count() > 0) {
	        return;
	    }
    	Map<String, String> roles = Map.of(
    	        "ROLE_ADMIN", "Administrator with full access",
    	        "ROLE_USER", "Regular user with limited access",
    	        "ROLE_MANAGER", "Manager with advanced permissions",
    	        "ROLE_OWNER", "Manager with advanced permissions",
    	        "ROLE_APPLICATION", "System application role"
    	    );

    	for (Map.Entry<String, String> entry : roles.entrySet()) {
            String roleName = entry.getKey();
            String description = entry.getValue();

            if (roleRepository.findByRoleName(roleName).isEmpty()) {
                Role role = new Role();
                role.setRoleName(roleName);
                role.setDescription(description); 
                roleRepository.save(role);
            }
        }
    	
    	
    	  if (countryRepository.count() > 0) {
    	        return;
    	    }
    	   Map<String, String> countryCodes = new LinkedHashMap<>();


    		       countryCodes.put("Albania", "+355");
    		        countryCodes.put("Algeria", "+213");
    		        countryCodes.put("Argentina", "+54");
    		        countryCodes.put("Armenia", "+374");
    		        countryCodes.put("Australia", "+61");
    		        countryCodes.put("Austria", "+43");
    		        countryCodes.put("Azerbaijan", "+994");
    		        countryCodes.put("Bahrain", "+973");
    		        countryCodes.put("Belgium", "+32");
    		        countryCodes.put("Bhutan", "+975");
    		        countryCodes.put("Brazil", "+55");
    		        countryCodes.put("Canada", "+1");
    		        countryCodes.put("Chile", "+56");
    		        countryCodes.put("China", "+86");
    		        countryCodes.put("Cyprus", "+357");
    		        countryCodes.put("Denmark", "+45");
    		        countryCodes.put("Egypt", "+20");
    		        countryCodes.put("Ethiopia", "+251");
    		        countryCodes.put("Finland", "+358");
    		        countryCodes.put("Fiji", "+679");
    		        countryCodes.put("France", "+33");
    		        countryCodes.put("Georgia", "+995");
    		        countryCodes.put("Germany", "+49");
    		        countryCodes.put("Greece", "+30");
    		        countryCodes.put("Hungary", "+36");
    		        countryCodes.put("Iceland", "+354");
    		        countryCodes.put("India", "+91");
    		        countryCodes.put("Iran", "+98");
    		        countryCodes.put("Iraq", "+964");
    		        countryCodes.put("Ireland", "+353");
    		        countryCodes.put("Israel", "+972");
    		        countryCodes.put("Italy", "+39");
    		        countryCodes.put("Jordan", "+962");
    		        countryCodes.put("Korea (North)", "+850");
    		        countryCodes.put("Korea (South)", "+82");
    		        countryCodes.put("Malaysia", "+60");
    		        countryCodes.put("Maldives", "+960");
    		        countryCodes.put("Malta", "+356");
    		        countryCodes.put("Mexico", "+52");
    		        countryCodes.put("Nepal", "+977");
    		        countryCodes.put("Netherlands", "+31");
    		        countryCodes.put("New Zealand", "+64");
    		        countryCodes.put("Nigeria", "+234");
    		        countryCodes.put("North Macedonia", "+389");
    		        countryCodes.put("Norway", "+47");
    		        countryCodes.put("Oman", "+968");
    		        countryCodes.put("Philippines", "+63");
    		        countryCodes.put("Poland", "+48");
    		        countryCodes.put("Portugal", "+351");
    		        countryCodes.put("Qatar", "+974");
    		        countryCodes.put("Romania", "+40");
    		        countryCodes.put("Russia", "+7");
    		        countryCodes.put("Serbia", "+381");
    		        countryCodes.put("Singapore", "+65");
    		        countryCodes.put("Somalia", "+252");
    		        countryCodes.put("South Africa", "+27");
    		        countryCodes.put("South Sudan", "+211");
    		        countryCodes.put("Spain", "+34");
    		        countryCodes.put("Sri Lanka", "+94");
    		        countryCodes.put("Sudan", "+249");
    		        countryCodes.put("Turkey", "+90");
    		        countryCodes.put("Uganda", "+256");
    		        countryCodes.put("Ukraine", "+380");
    		        countryCodes.put("United Arab Emirates", "+971");
    		        countryCodes.put("United States", "+1");
    		        countryCodes.put("United Kingdom", "+44");
    		        countryCodes.put("Uzbekistan", "+998");
    		        countryCodes.put("Vanuatu", "+678");
    		        countryCodes.put("Vatican City", "+39");
    	 countryCodes.forEach((country, countryCode) -> System.out.println(country + ": " + countryCode));

    	
    	for (Map.Entry<String, String> entry : countryCodes.entrySet()) {
            String countryCode = entry.getValue();
            String country = entry.getKey();

            if (countryRepository.findByCountryCode(country).isEmpty()) {
                Country countries1= new Country();
                countries1.setCountryCode(countryCode); 
                countries1.setCountry(country);
                countryRepository.save(countries1);
            }
        }
    	
    	
    
        System.out.println("Roles and Countries seeded successfully!");
    }
}