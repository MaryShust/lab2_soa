package inf_system.lab2.bars.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class DisciplineStore {

    private final Set<Long> knownDisciplines;
    private final Map<Long, Set<Long>> disciplineLabWorks = new ConcurrentHashMap<>();

    public DisciplineStore(@Value("${bars.disciplines:1,2,3}") String configured) {
        this.knownDisciplines = Arrays.stream(configured.split(","))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .map(Long::valueOf)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public boolean add(Long disciplineId, Long labWorkId) {
        Set<Long> labWorks = disciplineLabWorks.computeIfAbsent(disciplineId,
                key -> ConcurrentHashMap.newKeySet());
        return labWorks.add(labWorkId);
    }

    public boolean contains(Long disciplineId, Long labWorkId) {
        Set<Long> labWorks = disciplineLabWorks.get(disciplineId);
        return labWorks != null && labWorks.contains(labWorkId);
    }

    public Set<Long> labWorksOf(Long disciplineId) {
        return Collections.unmodifiableSet(disciplineLabWorks.getOrDefault(disciplineId, Set.of()));
    }

    public boolean disciplineExists(Long disciplineId) {
        return disciplineId != null && knownDisciplines.contains(disciplineId);
    }
}
