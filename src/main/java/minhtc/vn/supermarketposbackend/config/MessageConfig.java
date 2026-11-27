package minhtc.vn.supermarketposbackend.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.util.Locale;

/**
 * Configuration class for Internationalization (i18n) support.
 * This class configures how messages are resolved and how the user's locale is determined.
 */
@Configuration
public class MessageConfig {

    /**
     * Configures the MessageSource bean to load messages from properties files.
     *
     * @return The configured MessageSource.
     */
    @Bean
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        // Sets the base name for message files. Spring will look for files like messages.properties,
        // messages_en.properties, messages_vi.properties in the 'src/main/resources/i18n' directory.
        messageSource.setBasename("classpath:i18n/messages");
        // Sets the default encoding to UTF-8 to support special characters (e.g., Vietnamese).
        messageSource.setDefaultEncoding("UTF-8");
        // If a message code is not found, return the code itself instead of throwing an exception.
        messageSource.setUseCodeAsDefaultMessage(true);
        return messageSource;
    }

    /**
     * Configures the LocaleResolver to determine the current locale based on the session.
     *
     * @return The configured LocaleResolver.
     */
    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        // Đặt ngôn ngữ mặc định nếu client không gửi header
        resolver.setDefaultLocale(new Locale("vi"));
        return resolver;
    }
}
