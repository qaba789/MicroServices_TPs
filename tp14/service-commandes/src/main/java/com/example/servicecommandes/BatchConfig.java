package com.example.servicecommandes;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class BatchConfig {

    @Bean
    FlatFileItemReader<Commande> reader() {
        return new FlatFileItemReaderBuilder<Commande>()
                .name("lecteurCommandes")
                .resource(new ClassPathResource("commandes.csv"))
                .linesToSkip(1)
                .delimited()
                .names("client", "produitId", "quantite", "montant")
                .targetType(Commande.class)
                .build();
    }

    @Bean
    ItemProcessor<Commande, Commande> processor() {
        return commande -> {
            if (commande.getQuantite() <= 0) {
                return null;
            }
            return commande;
        };
    }

    @Bean
    ItemWriter<Commande> writer(CommandeService service) {
        return chunk -> chunk.forEach(service::enregistrer);
    }

    @Bean
    Step etape(JobRepository repo, PlatformTransactionManager tx, FlatFileItemReader<Commande> reader,
               ItemProcessor<Commande, Commande> proc, ItemWriter<Commande> writer) {
        return new StepBuilder("etape1", repo)
                .<Commande, Commande>chunk(100, tx)
                .reader(reader)
                .processor(proc)
                .writer(writer)
                .faultTolerant()
                .skip(FlatFileParseException.class)
                .skipLimit(5)
                .retry(TransientDataAccessException.class)
                .retryLimit(3)
                .build();
    }

    @Bean
    Job importJob(JobRepository repo, Step etape) {
        return new JobBuilder("import", repo).start(etape).build();
    }
}
