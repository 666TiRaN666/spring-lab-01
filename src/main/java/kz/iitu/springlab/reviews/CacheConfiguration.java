package kz.iitu.springlab.reviews;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/** Caching is switched on in its own configuration class, not on the application class. */
@Configuration
@EnableCaching
public class CacheConfiguration { }
