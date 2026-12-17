package sadnex.is.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {
    private static final String APPLICATION = "200.html";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(false)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String path, Resource location) throws IOException {
                        Resource file = super.getResource(path, location);
                        return file == null && isPage(path) ? super.getResource(APPLICATION, location) : file;
                    }
                });
    }

    private static boolean isPage(String path) {
        return !path.matches("(api|actuator)(/.*)?") && StringUtils.getFilenameExtension(path) == null;
    }
}
