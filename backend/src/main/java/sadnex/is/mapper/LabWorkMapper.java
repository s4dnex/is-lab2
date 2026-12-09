package sadnex.is.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.ImportLabWorkRequest;
import sadnex.is.dto.request.LabWorkRequest;
import sadnex.is.dto.response.LabWorkResponse;
import sadnex.is.entity.Coordinates;
import sadnex.is.entity.Discipline;
import sadnex.is.entity.LabWork;
import sadnex.is.entity.Person;

@Component
@RequiredArgsConstructor
public class LabWorkMapper {
    private final CoordinatesMapper coordinatesMapper;
    private final DisciplineMapper disciplineMapper;
    private final PersonMapper personMapper;
    private final UserMapper userMapper;

    public LabWorkResponse toResponse(LabWork labWork) {
        return new LabWorkResponse(
                labWork.getId(),
                labWork.getName(),
                coordinatesMapper.toResponse(labWork.getCoordinates()),
                labWork.getCreationDate(),
                labWork.getDescription(),
                labWork.getDifficulty(),
                disciplineMapper.toResponse(labWork.getDiscipline()),
                labWork.getMinimalPoint(),
                personMapper.toResponse(labWork.getAuthor()),
                userMapper.toOwnerResponse(labWork.getOwner())
        );
    }

    public void apply(LabWorkRequest request,
                      Coordinates coordinates,
                      Discipline discipline,
                      Person author,
                      LabWork labWork) {
        labWork.setName(request.name());
        labWork.setCoordinates(coordinates);
        labWork.setDescription(request.description());
        labWork.setDifficulty(request.difficulty());
        labWork.setDiscipline(discipline);
        labWork.setMinimalPoint(request.minimalPoint());
        labWork.setAuthor(author);
    }
    
    public void apply(ImportLabWorkRequest record,
                      Coordinates coordinates,
                      Discipline discipline,
                      Person author,
                      LabWork labWork) {
        labWork.setName(record.name());
        labWork.setCoordinates(coordinates);
        labWork.setDescription(record.description());
        labWork.setDifficulty(record.difficulty());
        labWork.setDiscipline(discipline);
        labWork.setMinimalPoint(record.minimalPoint());
        labWork.setAuthor(author);
    }
}
