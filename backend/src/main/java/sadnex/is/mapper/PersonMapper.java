package sadnex.is.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.ImportPersonRequest;
import sadnex.is.dto.request.PersonRequest;
import sadnex.is.dto.response.PersonResponse;
import sadnex.is.entity.Location;
import sadnex.is.entity.Person;

@Component
@RequiredArgsConstructor
public class PersonMapper {
    private final LocationMapper locationMapper;
    private final UserMapper userMapper;

    public PersonResponse toResponse(Person person) {
        return new PersonResponse(
                person.getId(),
                person.getName(),
                person.getEyeColor(),
                person.getHairColor(),
                locationMapper.toResponse(person.getLocation()),
                person.getBirthday(),
                person.getWeight(),
                person.getPassportID(),
                userMapper.toOwnerResponse(person.getOwner())
        );
    }

    public void apply(PersonRequest request, Location location, Person person) {
        person.setName(request.name());
        person.setEyeColor(request.eyeColor());
        person.setHairColor(request.hairColor());
        person.setLocation(location);
        person.setBirthday(request.birthday());
        person.setWeight(request.weight());
        person.setPassportID(request.passportID());
    }
    
    public void apply(ImportPersonRequest record, Location location, Person person) {
        person.setName(record.name());
        person.setEyeColor(record.eyeColor());
        person.setHairColor(record.hairColor());
        person.setLocation(location);
        person.setBirthday(record.birthday());
        person.setWeight(record.weight());
        person.setPassportID(record.passportID());
    }
}
