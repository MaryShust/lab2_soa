package inf_system.lab2.bars.web;

import inf_system.lab2.bars.model.LabWork;
import inf_system.lab2.bars.service.BarsService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/discipline")
public class DisciplineController {

    private final BarsService barsService;

    public DisciplineController(BarsService barsService) {
        this.barsService = barsService;
    }

    @PostMapping("/{discipline-id}/labwork/{labwork-id}/add")
    public LabWork addLabWorkToDiscipline(@PathVariable("discipline-id") Long disciplineId,
                                          @PathVariable("labwork-id") Long labWorkId) {
        return barsService.addLabWorkToDiscipline(disciplineId, labWorkId);
    }
}
