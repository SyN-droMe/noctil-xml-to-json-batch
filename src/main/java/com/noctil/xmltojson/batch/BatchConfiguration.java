package com.noctil.xmltojson.batch;

import com.noctil.xmltojson.json.StreamingJsonWriter;
import com.noctil.xmltojson.mapping.MappingConfig;
import com.noctil.xmltojson.mapping.MappingLoader;
import com.noctil.xmltojson.mapping.MappingProcessor;
import com.noctil.xmltojson.model.XmlNode;
import com.noctil.xmltojson.xml.XmlNodeUnmarshaller;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParametersValidator;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.xml.StaxEventItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Map;

@Configuration
public class BatchConfiguration {

    @Bean
    public JobParametersValidator recordingJobParametersValidator() {
        return new RecordingJobParametersValidator();
    }

    @Bean
    public Job xmlToJsonJob(JobRepository jobRepository,
                            Step convertRecordingsStep,
                            JobParametersValidator recordingJobParametersValidator) {
        return new JobBuilder("xmlToJsonJob", jobRepository)
                .validator(recordingJobParametersValidator)
                .incrementer(new RunIdIncrementer())
                .start(convertRecordingsStep)
                .build();
    }

    @Bean
    public Step convertRecordingsStep(JobRepository jobRepository,
                                      PlatformTransactionManager transactionManager,
                                      StaxEventItemReader<XmlNode> recordingReader,
                                      MappingProcessor recordingProcessor,
                                      StreamingJsonWriter jsonWriter,
                                      @Value("${app.chunk-size:100}") int chunkSize) {
        return new StepBuilder("convertRecordingsStep", jobRepository)
                .<XmlNode, Map<String, Object>>chunk(chunkSize, transactionManager)
                .reader(recordingReader)
                .processor(recordingProcessor)
                .writer(jsonWriter)
                .build();
    }

    @Bean
    @StepScope
    public MappingConfig mappingConfig(MappingLoader mappingLoader,
                                       @Value("#{jobParameters['mappingFile'] ?: 'classpath:mapping.yaml'}")
                                       String mappingFile) {
        return mappingLoader.load(mappingFile);
    }

    @Bean
    @StepScope
    public StaxEventItemReader<XmlNode> recordingReader(
            @Value("#{jobParameters['inputFile']}") String inputFile,
            MappingConfig mappingConfig) {
        StaxEventItemReader<XmlNode> reader = new StaxEventItemReader<>();
        reader.setName("recordingReader");
        reader.setResource(new FileSystemResource(inputFile));
        reader.setFragmentRootElementName(mappingConfig.getRecordElement());
        reader.setUnmarshaller(new XmlNodeUnmarshaller());
        reader.setStrict(true);
        // The writer is not restart-aware: on restart we want to reprocess the whole
        // file and truncate the output rather than skip already-read records.
        reader.setSaveState(false);
        return reader;
    }

    @Bean
    @StepScope
    public MappingProcessor recordingProcessor(MappingConfig mappingConfig) {
        return new MappingProcessor(mappingConfig);
    }

    @Bean
    @StepScope
    public StreamingJsonWriter jsonWriter(@Value("#{jobParameters['outputFile']}") String outputFile,
                                          MappingConfig mappingConfig) {
        return new StreamingJsonWriter(outputFile, mappingConfig.getRootName());
    }
}
