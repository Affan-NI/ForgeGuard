package com.jmi.pdm.config;

import com.jmi.pdm.domain.AppUser;
import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MachineType;
import com.jmi.pdm.domain.Role;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.jpa.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** First-start bootstrap: default accounts and a demo shop floor. Disable with pdm.seed.demo-data=false. */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository users;
    private final MachineRepository machines;
    private final PasswordEncoder encoder;
    private final PdmProperties props;

    public DataInitializer(UserRepository users, MachineRepository machines, PasswordEncoder encoder,
                           PdmProperties props) {
        this.users = users;
        this.machines = machines;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        PdmProperties.Seed seed = props.getSeed();

        if (users.count() == 0) {
            // an engineer account is always bootstrapped, otherwise nobody could log in
            users.save(new AppUser("engineer", encoder.encode(seed.getEngineerPassword()),
                    "Maintenance Engineer", Role.MAINTENANCE_ENGINEER));
            if (seed.isDemoData()) {
                users.save(new AppUser("operator", encoder.encode(seed.getOperatorPassword()),
                        "Machine Operator", Role.OPERATOR));
            }
            log.warn("Default accounts created (engineer / operator). CHANGE THEIR PASSWORDS before any real use.");
        }

        if (seed.isDemoData() && machines.count() == 0) {
            machines.save(new Machine("MILL-01", "Milling Machine 1", MachineType.L, "Bay A", true));
            machines.save(new Machine("MILL-02", "Milling Machine 2", MachineType.M, "Bay A", true));
            machines.save(new Machine("MILL-03", "Milling Machine 3", MachineType.H, "Bay B", true));
            machines.save(new Machine("LATHE-01", "CNC Lathe 1", MachineType.L, "Bay B", true));
            machines.save(new Machine("LATHE-02", "CNC Lathe 2", MachineType.M, "Bay C", true));
            machines.save(new Machine("DRILL-01", "Drill Press 1", MachineType.L, "Bay C", true));
            machines.save(new Machine("DRILL-02", "Drill Press 2", MachineType.M, "Bay D", true));
            machines.save(new Machine("CNC-01", "Machining Centre 1", MachineType.H, "Bay D", true));
            log.info("Demo machines created.");
        }
    }
}
