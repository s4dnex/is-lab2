package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import sadnex.is.dto.request.ImportFileRequest;
import sadnex.is.dto.response.ImportOperationResponse;
import sadnex.is.exception.ImportFileException;
import sadnex.is.exception.SqlStates;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.UserPrincipal;
import sadnex.is.util.ImportFileReader;
import sadnex.is.util.QrImportDecoder;

import java.io.IOException;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImportService {
    private final QrImportDecoder decoder;
    private final ImportFileReader reader;
    private final LabWorkImporter importer;
    private final ImportHistoryService history;
    private final CurrentUser currentUser;

    public ImportOperationResponse importFile(MultipartFile upload) {
        UserPrincipal principal = currentUser.getPrincipal();
        long operationId = history.start(principal.getId(), upload.getOriginalFilename());
        try {
            ImportFileRequest file = reader.read(decoder.decode(upload.getBytes()));
            int added = importer.importAll(file, principal.getId());
            return history.succeed(operationId, added);
        } catch (ImportFileException e) {
            history.fail(operationId, describe(e));
            throw e.withOperationId(operationId);
        } catch (IOException e) {
            history.fail(operationId, "The uploaded file could not be read");
            throw new ImportFileException("The uploaded file could not be read").withOperationId(operationId);
        } catch (RuntimeException e) {
            history.fail(operationId, SqlStates.isConcurrencyFailure(e)
                    ? "The data was changed by another user at the same time; try again"
                    : "Internal server error");
            if (!SqlStates.isConcurrencyFailure(e)) {
                log.error("Import operation {} failed", operationId, e);
            }
            throw e;
        }
    }

    private static String describe(ImportFileException e) {
        if (e.getErrors().isEmpty()) {
            return e.getMessage();
        }
        var first = e.getErrors().getFirst();
        return e.getMessage() + ". First: " + first.field() + ": " + first.message();
    }
}
