package kz.cleaning.ais.shift;

import kz.cleaning.ais.common.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;
import java.time.*;
import java.math.*;
import java.util.*;
import java.security.Principal;
import static java.math.RoundingMode.HALF_UP;

@RestController
@RequestMapping("/api")
@Transactional
public class ShiftController {
    final JdbcTemplate db;
    public ShiftController(JdbcTemplate db) { this.db = db; }

    static void check(boolean ok, String error) {
        if (!ok) throw new BadRequestException(error);
    }
    Map<String,Object> one(String sql, Object... args) {
        var rows = db.queryForList(sql,args);
        if (rows.isEmpty()) throw new NotFoundException("Запись недоступна");
        return rows.getFirst();
    }
    long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        db.update(c -> {
            var ps = c.prepareStatement(sql,new String[]{"id"});
            for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
            return ps;
        },keys);
        return keys.getKey().longValue();
    }
    long uid(Principal p) {
        return (long)one("select id from users where login=? and active",p.getName()).get("id");
    }
    Map<String,Object> lock(long id) {
        return one("select * from shifts where id=? for update",id);
    }
    long member(long id, Principal p) {
        return (long)one("select id from shift_workers where shift_id=? and worker_id=?",id,uid(p)).get("id");
    }
    @GetMapping("/manager/workers")
    public List<?> workers() {
        return db.queryForList("select id,full_name as name,hourly_rate as rate from users where active and role='CLEANER' order by id");
    }
    record Plan(long objectId, LocalDateTime startsAt, LocalDateTime endsAt, List<Long> workerIds) {}
    @PostMapping("/manager/shifts")
    public Map<String,Long> create(@RequestBody Plan plan) {
        var ids=plan.workerIds();
        check(ids!=null && !ids.isEmpty() && !ids.contains(null) && new HashSet<>(ids).size()==ids.size(),"Проверьте состав бригады");
        check(plan.startsAt()!=null && plan.endsAt()!=null && plan.endsAt().isAfter(plan.startsAt()),"Проверьте время");
        var site=one("select o.exit_price,c.currency_code from cleaning_objects o join contracts c on c.id=o.contract_id where o.id=?",plan.objectId());
        var price=((BigDecimal)site.get("exit_price")).multiply(fx((String)site.get("currency_code"))).setScale(2,HALF_UP);
        check(price.signum()>0 && price.precision()<=14,"Цена вне диапазона");
        long id=insert("insert into shifts(object_id,starts_at,ends_at,exit_price_kzt) values(?,?,?,?)",plan.objectId(),plan.startsAt(),plan.endsAt(),price);
        for(long worker:ids)
            check(db.update("insert into shift_workers(shift_id,worker_id,hourly_rate_snapshot) select ?,id,hourly_rate from users where id=? and active and role='CLEANER' and hourly_rate is not null",id,worker)==1,"Клинер недоступен");
        // snapshot
        return Map.of("id",id);
    }
    BigDecimal fx(String code) {
        if ("KZT".equals(code)) return BigDecimal.ONE;
        var rates=db.queryForList("select kzt_per_unit from currency_rates where currency_code=? order by effective_at desc,id desc limit 1",BigDecimal.class,code);
        check(!rates.isEmpty(),"Курс не задан");
        return rates.getFirst();
    }
    @GetMapping("/manager/shifts")
    public List<Map<String,Object>> calendar(@RequestParam(required=false) LocalDateTime from,
            @RequestParam(required=false) LocalDateTime to,@RequestParam(required=false) Long objectId) {
        check(from==null || to==null || from.isBefore(to),"Проверьте период");
        var args=new ArrayList<Object>();
        String sql="select s.*,o.name,o.address from shifts s join cleaning_objects o on o.id=s.object_id where 1=1";
        if(from!=null){sql+=" and s.ends_at>?"; args.add(from);}
        if(to!=null){sql+=" and s.starts_at<?"; args.add(to);}
        if(objectId!=null){sql+=" and s.object_id=?"; args.add(objectId);}
        return enrich(db.queryForList(sql+" order by starts_at,s.id",args.toArray()),null);
    }
    @GetMapping("/cleaner/shifts")
    public List<?> mine(Principal p) {
        long user=uid(p);
        return enrich(db.queryForList("select s.id,s.object_id,s.starts_at,s.ends_at,s.status,s.note,o.name,o.address from shifts s join cleaning_objects o on o.id=s.object_id join shift_workers w on w.shift_id=s.id where w.worker_id=? order by starts_at",user),user);
    }
    List<Map<String,Object>> enrich(List<Map<String,Object>> rows,Long user) {
        for(var row:rows){
            Object id=row.get("id");
            if(user==null) row.put("workers",db.queryForList("select u.id,u.full_name as name,w.hourly_rate_snapshot as rate from shift_workers w join users u on u.id=w.worker_id where shift_id=? order by u.id",id));
            String logs="select l.*,w.worker_id from work_logs l join shift_workers w on w.id=l.shift_worker_id where w.shift_id=?";
            row.put("logs",user==null?db.queryForList(logs,id):db.queryForList(logs+" and w.worker_id=?",id,user));
            // details
        }
        return rows;
    }
    @PostMapping("/cleaner/shifts/{id}/{action:start|stop}")
    public void clock(@PathVariable long id,@PathVariable String action,Principal p) {
        var state=lock(id).get("status");
        long assignment=member(id,p);
        check(Set.of("PLANNED","IN_PROGRESS","REWORK").contains(state),"Смена закрыта");
        var now=LocalDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        if(action.equals("start")){
            check(db.queryForObject("select count(*) from work_logs where shift_worker_id=? and ended_at is null",Long.class,assignment)==0,"Работа уже начата");
            db.update("insert into work_logs(shift_worker_id,started_at,kind) values(?,?,?)",assignment,now,state.equals("REWORK")?"REWORK":"PRIMARY");
            db.update("update shifts set status='IN_PROGRESS' where id=? and status='PLANNED'",id);
        } else check(db.update("update work_logs set ended_at=? where shift_worker_id=? and ended_at is null and started_at<?",now,assignment,now)==1,"Нет открытого интервала с более ранним началом");
    }
}
