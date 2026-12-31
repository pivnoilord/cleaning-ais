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
        var site=one("select exit_price,price_currency from cleaning_objects where id=?",plan.objectId());
        var source=(BigDecimal)site.get("exit_price");
        var code=(String)site.get("price_currency");
        Long rateId=null;
        BigDecimal rate=BigDecimal.ONE;
        if (!"RUB".equals(code)) {
            var rates=db.queryForList("select id,rub_per_unit from currency_rates where currency_code=? order by effective_at desc,id desc limit 1",code);
            check(!rates.isEmpty(),"Currency rate is not set");
            rate=(BigDecimal)rates.getFirst().get("rub_per_unit");
            rateId=((Number)rates.getFirst().get("id")).longValue();
        }
        var price=source.multiply(rate).setScale(2,HALF_UP);
        check(price.signum()>0 && price.precision()<=14,"Цена вне диапазона");
        long id=insert("insert into shifts(object_id,starts_at,ends_at,exit_price_rub,source_price,source_currency,source_rate,source_rate_id) values(?,?,?,?,?,?,?,?)",plan.objectId(),plan.startsAt(),plan.endsAt(),price,source,code,rate,rateId);
        for(long worker:ids)
            check(db.update("insert into shift_workers(shift_id,worker_id,hourly_rate_snapshot) select ?,id,hourly_rate from users where id=? and active and role='CLEANER' and hourly_rate is not null",id,worker)==1,"Клинер недоступен");
        db.update("insert into shift_tasks(shift_id,name,mandatory) select ?,name,mandatory from site_tasks where object_id=?",id,plan.objectId());
        return Map.of("id",id);
    }
    BigDecimal fx(String code) {
        if ("RUB".equals(code)) return BigDecimal.ONE;
        var rates=db.queryForList("select rub_per_unit from currency_rates where currency_code=? order by effective_at desc,id desc limit 1",BigDecimal.class,code);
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
            row.put("tasks",db.queryForList("select * from shift_tasks where shift_id=? order by id",id));
            row.put("photos",db.queryForList("select id from shift_photos where shift_id=?",id));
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
            long worker=uid(p);
            one("select id from users where id=? for update",worker);
            check(db.queryForObject("select count(*) from work_logs l join shift_workers w on w.id=l.shift_worker_id where w.worker_id=? and ended_at is null",Long.class,worker)==0,"Работа уже начата");
            db.update("insert into work_logs(shift_worker_id,started_at,kind) values(?,?,?)",assignment,now,state.equals("REWORK")?"REWORK":"PRIMARY");
            db.update("update shifts set status='IN_PROGRESS' where id=? and status='PLANNED'",id);
        } else check(db.update("update work_logs set ended_at=? where shift_worker_id=? and ended_at is null and started_at<?",now,assignment,now)==1,"Нет открытого интервала с более ранним началом");
    }

    @GetMapping("/manager/objects/{id}/tasks")
    public List<?> template(@PathVariable long id){
        return db.queryForList("select * from site_tasks where object_id=? order by id",id);
    }
    static String label(String s,int max){
        check(s!=null && !s.isBlank() && s.length()<=max,"Проверьте текст поля");
        return s.strip();
    }
    @PostMapping("/manager/objects/{id}/tasks")
    public void edit(@PathVariable long id,@RequestParam(required=false) String name,
                     @RequestParam(defaultValue="false") boolean mandatory,@RequestParam(required=false) Long removeId){
        one("select id from cleaning_objects where id=?",id);
        if(removeId!=null) check(db.update("delete from site_tasks where object_id=? and id=?",id,removeId)==1,"Нет пункта");
        else db.update("insert into site_tasks(object_id,name,mandatory) values(?,?,?)",id,label(name,200),mandatory);
    }
    void editable(long id,Principal p){
        var state=lock(id).get("status");
        member(id,p);
        check(Set.of("IN_PROGRESS","REWORK").contains(state),"Смена недоступна для изменения");
    }
    @PostMapping("/cleaner/shifts/{id}/task")
    public void tick(@PathVariable long id,@RequestParam long taskId,@RequestParam boolean done,Principal p){
        editable(id,p);
        check(db.update("update shift_tasks set done=? where id=? and shift_id=?",done,taskId,id)==1,"Нет пункта");
    }
    @PostMapping("/cleaner/shifts/{id}/photo")
    public void upload(@PathVariable long id,@RequestParam MultipartFile file,Principal p){
        editable(id,p);
        check(file.getSize()<=5242880 && db.queryForObject("select count(*) from shift_photos where shift_id=?",Long.class,id)<10,"До 10 фото по 5 МиБ");
        try(var input=new javax.imageio.stream.MemoryCacheImageInputStream(file.getInputStream())){
            var reader=javax.imageio.ImageIO.getImageReaders(input).next();
            try{
                reader.setInput(input);
                String type=reader.getFormatName().toLowerCase(Locale.ROOT);
                check(Set.of("jpeg","png").contains(type) && (long)reader.getWidth(0)*reader.getHeight(0)<=25000000,"JPEG или PNG до 25 Мп");
                reader.read(0);
                db.update("insert into shift_photos(shift_id,author,mime,content) values(?,?,?,?)",id,uid(p),"image/"+type,file.getBytes());
            } finally { reader.dispose(); }
        } catch(java.io.IOException | NoSuchElementException e){throw new BadRequestException("Неверное изображение");}
    }
    @GetMapping("/photos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable long id,Principal p){
        var r=one("select mime,content from shift_photos f where f.id=? and exists(select 1 from users u where u.id=? and (u.role='MANAGER' or exists(select 1 from shift_workers w where w.shift_id=f.shift_id and w.worker_id=u.id)))",id,uid(p));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType((String)r.get("mime"))).body((byte[])r.get("content"));
    }
    @PostMapping("/cleaner/shifts/{id}/submit")
    public void submit(@PathVariable long id,Principal p){
        editable(id,p);
        check(db.queryForObject("select count(*) from shift_tasks where shift_id=? and mandatory and not done",Long.class,id)==0,"Выполните обязательные задачи");
        check(db.queryForObject("select count(*) from work_logs l join shift_workers w on w.id=l.shift_worker_id where w.shift_id=? and ended_at is null",Long.class,id)==0,"Завершите работу всей бригады");
        if ("REWORK".equals(lock(id).get("status"))) {
            check(db.queryForObject("select count(*) from work_logs l join shift_workers w on w.id=l.shift_worker_id where w.shift_id=? and l.kind='REWORK' and l.started_at >= (select max(reviewed_at) from shift_reviews where shift_id=?)",Long.class,id,id)>0,"Отметьте время доработки");
        }
        db.update("update shifts set status='SUBMITTED' where id=?",id);
    }

    @PostMapping("/manager/shifts/{id}/{decision:approve|return}")
    public void review(@PathVariable long id,@PathVariable String decision,@RequestParam(required=false) String note,Principal p){
        var row=lock(id);
        boolean approve=decision.equals("approve");
        String next=approve?"APPROVED":"REWORK";
        String comment=approve?null:label(note,1000);
        if(next.equals(row.get("status")) && Objects.equals(comment,row.get("note"))) return;
        check("SUBMITTED".equals(row.get("status")),"Смена не отправлена");
        db.update("insert into shift_reviews(shift_id,reviewer,reviewed_at,decision,note) values(?,?,?,?,?)",id,uid(p),LocalDateTime.now(ZoneOffset.UTC),next,comment);
        db.update("update shifts set status=?,note=? where id=?",next,comment,id);
    }

    record Quote(Long version,BigDecimal rub){}
    Quote quote(BigDecimal price,String currency){
        check(price.signum()>0 && price.scale()<=2 && price.compareTo(BigDecimal.TEN.pow(10))<0,"Проверьте цену");
        if(currency.equals("RUB")) return new Quote(null,price);
        var list=db.queryForList("select id,rub_per_unit from currency_rates where currency_code=? order by effective_at desc,id desc limit 1",currency);
        check(!list.isEmpty(),"Курс не задан");
        var r=list.getFirst();
        var rub=price.multiply((BigDecimal)r.get("rub_per_unit")).setScale(2,HALF_UP);
        check(rub.signum()>0 && rub.precision()<=12,"Сумма вне диапазона");
        return new Quote((Long)r.get("id"),rub);
    }
    @GetMapping("/manager/materials")
    public List<?> materials(){return db.queryForList("select * from materials order by id");}

    @PostMapping("/manager/materials")
    public void material(@RequestParam String name,@RequestParam String unit,@RequestParam BigDecimal price,@RequestParam String currency){
        var q=quote(price,currency);
        db.update("insert into materials(name,unit,price,currency,rate_id,rub) values(?,?,?,?,?,?)",label(name,150),label(unit,30),price,currency,q.version(),q.rub());
    }
    @PostMapping("/manager/workers/{id}/rate")
    public void rate(@PathVariable long id,@RequestParam BigDecimal price,@RequestParam String currency){
        var q=quote(price,currency);
        check(db.update("update users set hourly_rate=? where id=? and role='CLEANER'",q.rub(),id)==1,"Нет клинера");
        db.update("insert into worker_rates(worker_id,price,currency,rate_id,rub) values(?,?,?,?,?)",id,price,currency,q.version(),q.rub());
    }
    @PostMapping("/manager/shifts/{id}/usage")
    public void usage(@PathVariable long id,@RequestParam long materialId,@RequestParam BigDecimal qty,
            @RequestHeader(value="Idempotency-Key",required=false) String key,Principal p){
        check(key != null,"Idempotency-Key is required");
        lock(id);
        if (key != null) {
            try { check(UUID.fromString(key).toString().equals(key),"Invalid request key"); }
            catch (IllegalArgumentException ex) { throw new BadRequestException("Invalid request key"); }
            var old=db.queryForList("select material_id,qty from material_usage where shift_id=? and request_key=?",id,key);
            if (!old.isEmpty()) {
                var item=old.getFirst();
                check(((Number)item.get("material_id")).longValue()==materialId &&
                      ((BigDecimal)item.get("qty")).compareTo(qty)==0,"Request key has different parameters");
                return;
            }
        }
        check(qty.signum()>0 && qty.scale()<=3 && qty.compareTo(BigDecimal.TEN.pow(9))<0,"Проверьте количество");
        check(db.update("insert into material_usage(shift_id,material_id,qty,price,recorded_by,request_key) select ?,id,?,rub,?,? from materials where id=?",id,qty,uid(p),key,materialId)==1,"Нет материала");
    }

    // Managers can close an abandoned interval without impersonating a blocked cleaner.
    @PostMapping("/manager/shifts/{id}/close-log")
    public void closeLog(@PathVariable long id,@RequestParam long logId,@RequestParam LocalDateTime endedAt) {
        lock(id);
        var log=one("select l.* from work_logs l join shift_workers w on w.id=l.shift_worker_id where l.id=? and w.shift_id=? for update",logId,id);
        var start=((java.sql.Timestamp)log.get("started_at")).toLocalDateTime();
        check(log.get("ended_at")==null && endedAt.isAfter(start) && !endedAt.isAfter(LocalDateTime.now(ZoneOffset.UTC)),
                "Invalid interval end");
        db.update("update work_logs set ended_at=? where id=? and ended_at is null",endedAt,logId);
    }

    static class Totals {
        BigDecimal income=BigDecimal.ZERO,labor=BigDecimal.ZERO,materials=BigDecimal.ZERO;
        void print(Map<String,Object> row,BigDecimal fx){
            var cost=labor.add(materials);
            var profit=income.subtract(cost);
            row.put("income",income.divide(fx,2,HALF_UP));
            row.put("labor",labor.divide(fx,2,HALF_UP));
            row.put("materials",materials.divide(fx,2,HALF_UP));
            row.put("cost",cost.divide(fx,2,HALF_UP));
            row.put("profit",profit.divide(fx,2,HALF_UP));
            row.put("percent",cost.signum()==0?null:profit.movePointRight(2).divide(cost,2,HALF_UP));
        }
    }
    @GetMapping("/manager/report")
    public Map<String,Object> report(@RequestParam(required=false) LocalDateTime from,
            @RequestParam(required=false) LocalDateTime to,@RequestParam(required=false) Long objectId,
            @RequestParam(defaultValue="RUB") String currency){
        var fx=fx(currency);
        check(from==null || to==null || from.isBefore(to),"Invalid reporting period");
        // Revenue and materials are attributed to the shift start; labor is clipped
        // to the actual interval intersection with the half-open reporting period.
        var rows=calendar(null,null,objectId);
        var selected=new ArrayList<Map<String,Object>>();
        var sum=new Totals();
        for(var row:rows){
            var t=new Totals();
            var shiftStart=((java.sql.Timestamp)row.get("starts_at")).toLocalDateTime();
            boolean inPeriod=(from==null || !shiftStart.isBefore(from)) && (to==null || shiftStart.isBefore(to));
            boolean hasLabor=false;
            if(inPeriod && "APPROVED".equals(row.get("status"))) t.income=(BigDecimal)row.get("exit_price_rub");
            var people=db.queryForList("select w.id,u.full_name as name,w.hourly_rate_snapshot as rate from shift_workers w join users u on u.id=w.worker_id where shift_id=?",row.get("id"));
            for(var person:people){
                var times=db.queryForList("select started_at,ended_at from work_logs where shift_worker_id=? and ended_at is not null",person.get("id"));
                BigDecimal seconds=BigDecimal.ZERO;
                for(var log:times){
                    var start=((java.sql.Timestamp)log.get("started_at")).toLocalDateTime();
                    var end=((java.sql.Timestamp)log.get("ended_at")).toLocalDateTime();
                    if(from!=null && start.isBefore(from)) start=from;
                    if(to!=null && end.isAfter(to)) end=to;
                    if(end.isAfter(start)) {
                        hasLabor=true;
                        var duration=Duration.between(start,end);
                        seconds=seconds.add(BigDecimal.valueOf(duration.getSeconds())).add(BigDecimal.valueOf(duration.getNano(),9));
                    }
                }
                var rate=(BigDecimal)person.get("rate");
                var amount=seconds.multiply(rate).divide(BigDecimal.valueOf(3600),2,HALF_UP);
                person.put("hours",seconds.divide(BigDecimal.valueOf(3600),6,HALF_UP));
                person.put("rate",rate.divide(fx,2,HALF_UP));
                person.put("amount",amount.divide(fx,2,HALF_UP));
                t.labor=t.labor.add(amount);
            }
            if(!inPeriod && !hasLabor) continue;
            selected.add(row);
            var items=inPeriod?db.queryForList("select m.name,m.unit,a.qty,a.price from material_usage a join materials m on m.id=a.material_id where shift_id=?",row.get("id")):new ArrayList<Map<String,Object>>();
            for(var item:items){
                var price=(BigDecimal)item.get("price");
                var amount=price.multiply((BigDecimal)item.get("qty")).setScale(2,HALF_UP);
                item.put("price",price.divide(fx,2,HALF_UP));
                item.put("amount",amount.divide(fx,2,HALF_UP));
                t.materials=t.materials.add(amount);
            }
            row.keySet().retainAll(Set.of("id","object_id","name","starts_at","status"));
            row.put("people",people);
            row.put("items",items);
            t.print(row,fx);
            sum.income=sum.income.add(t.income);
            sum.labor=sum.labor.add(t.labor);
            sum.materials=sum.materials.add(t.materials);
        }
        var total=new LinkedHashMap<String,Object>();
        sum.print(total,fx);
        return Map.of("rows",selected,"total",total);
    }
}
