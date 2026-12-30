package kz.cleaning.ais.shift;

import jakarta.persistence.*;
import kz.cleaning.ais.catalog.CleaningObject;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity @Table(name="shifts")
public class Shift {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="object_id") private CleaningObject object;
 @Column(name="starts_at",nullable=false) private LocalDateTime startsAt;
 @Column(name="ends_at",nullable=false) private LocalDateTime endsAt;
 @Column(name="exit_price_rub",nullable=false,precision=14,scale=2) private BigDecimal exitPriceRub;
 protected Shift() {}
 public Shift(CleaningObject o, LocalDateTime s, LocalDateTime e, BigDecimal p){object=o;startsAt=s;endsAt=e;exitPriceRub=p;}
 public Long getId(){return id;} public CleaningObject getObject(){return object;} public LocalDateTime getStartsAt(){return startsAt;} public LocalDateTime getEndsAt(){return endsAt;} public BigDecimal getExitPriceRub(){return exitPriceRub;}
 public void setObject(CleaningObject v){object=v;} public void setStartsAt(LocalDateTime v){startsAt=v;} public void setEndsAt(LocalDateTime v){endsAt=v;} public void setExitPriceRub(BigDecimal v){exitPriceRub=v;}
}
