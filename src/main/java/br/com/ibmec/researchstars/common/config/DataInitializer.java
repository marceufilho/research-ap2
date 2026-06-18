package br.com.ibmec.researchstars.common.config;

import br.com.ibmec.researchstars.course.Course;
import br.com.ibmec.researchstars.course.CourseRepository;
import br.com.ibmec.researchstars.user.User;
import br.com.ibmec.researchstars.user.UserRepository;
import java.util.List;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataInitializer {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           CourseRepository courseRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        seedAdmin();
        seedCourses();
    }

    private void seedAdmin() {
        if (userRepository.existsByEmail("admin@ibmec.br")) {
            return;
        }
        User admin = new User();
        admin.setEmail("admin@ibmec.br");
        admin.setPasswordHash(passwordEncoder.encode("admin123"));
        admin.setRole(User.Role.ADMIN);
        userRepository.save(admin);
    }

    // Sem cursos cadastrados o autocadastro de professores (RF-01) fica bloqueado,
    // pois o curso é obrigatório. Garante uma lista inicial para a aplicação funcionar
    // de ponta a ponta logo no primeiro start.
    private void seedCourses() {
        List<Course> defaults = List.of(
            new Course("Ciência da Computação", "CC"),
            new Course("Engenharia de Software", "ESW"),
            new Course("Sistemas de Informação", "SI"),
            new Course("Administração", "ADM"),
            new Course("Direito", "DIR")
        );
        for (Course course : defaults) {
            if (!courseRepository.existsByCodeIgnoreCase(course.getCode())) {
                courseRepository.save(course);
            }
        }
    }
}
