package fluentq.cassandra.domain;

import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.NamingStrategy;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;
import com.datastax.oss.driver.api.mapper.entity.naming.NamingConvention;

@Entity(defaultKeyspace = "fluentq")
@NamingStrategy(convention = NamingConvention.EXACT_CASE)
public record Account(@PartitionKey String email, String displayName, Integer logins) {}
