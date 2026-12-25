package com.producing.global.ai.chunk;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;
import com.knuddels.jtokkit.api.EncodingType;
import com.producing.global.ai.token.TokenCounter;


import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PdfChunker implements Chunker{

    private static final int TARGET_CHUNK_TOKENS=500;
    private static final int MIN_CHUNK_SIZE_CHARS=200;

    // PdfTextExtractor puts this between pages.
    private static final char PAGE_SEPARATOR='\f';

    private final TokenTextSplitter splitter = TokenTextSplitter.builder()
            // Same encoding as TokenCounter, so sizes and counts agree.
            .withEncodingType(EncodingType.O200K_BASE)
            .withChunkSize(TARGET_CHUNK_TOKENS)
            .withMinChunkSizeChars(MIN_CHUNK_SIZE_CHARS)
            // The default silently drops pieces of 5 characters or fewer.
            .withMinChunkLengthToEmbed(0)
            .build();

    private final TokenCounter tokenCounter;


    @Override
    public List<Chunk> chunk(String extractedText) {
        List<Chunk> chunks = new ArrayList<>();
       String[] pages = extractedText.split("\f",-1);
       int pageOffset=0;
       int chunkIndex=0;
       for(int p=0;p<pages.length;p++){
        String pageText=pages[p];
        chunkIndex=chunkPage(pageText, pageOffset, p+1, chunkIndex, chunks);
        pageOffset+=pageText.length()+1;
       }
       return chunks;
    }

    private int chunkPage(
        String pageText,
        int pageOffset,
        int pageNumber,
        int chunkIndex,
        List<Chunk> chunks 
    ){
        

        if(pageText.isBlank()){
            return chunkIndex;
        }

        int cursor = 0;

        Document document = new Document(pageText);

        List<Document> newChunks=splitter.split(document);

        

        for(Document piece:newChunks){
            String content = piece.getText();
            int start = pageText.indexOf(content,cursor);
            if(start<0){
                throw new IllegalStateException("TokenTextSplitter returned text that is not a substrin of its source pae -"
                    +"can not compute a trustworth charStart/charEnd for it" );
            }

            int end = start+content.length();

            Chunk chunk = new Chunk(
                chunkIndex++,
                content,
                tokenCounter.count(content),
                pageOffset+start,
                pageOffset+end,
                pageNumber
            );

            chunks.add(chunk);
            cursor=end;

        }

 

        
        return chunkIndex;
    }
    
}
