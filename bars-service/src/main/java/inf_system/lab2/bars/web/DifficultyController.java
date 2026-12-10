package inf_system.lab2.bars.web;

import inf_system.lab2.bars.model.LabWork;
import inf_system.lab2.bars.service.BarsService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/labwork")
public class DifficultyController {

    private final BarsService barsService;

    public DifficultyController(BarsService barsService) {
        this.barsService = barsService;
    }

    @PostMapping("/{labwork-id}/difficulty/increase")
    public LabWork increaseDifficulty(@PathVariable("labwork-id") Long labWorkId,
                                      @RequestParam("steps-count") Integer stepsCount) {
        return barsService.increaseDifficulty(labWorkId, stepsCount);
    }
}
