import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;


enum SubscriberStatus { ACTIVE, UNSUBSCRIBED, BOUNCED }

class Subscriber {
    private final String id;
    private String name;
    private String email;
    private SubscriberStatus status;
    private final Set<String> tags = new HashSet<>();
    private final LocalDateTime createdAt;

    public Subscriber(String id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.status = SubscriberStatus.ACTIVE;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public SubscriberStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Set<String> getTags() { return Collections.unmodifiableSet(tags); }

    public void unsubscribe() { this.status = SubscriberStatus.UNSUBSCRIBED; }
    public void bounce() { this.status = SubscriberStatus.BOUNCED; }
    public void reactivate() { this.status = SubscriberStatus.ACTIVE; }

    public void addTag(String tag) { if (tag != null && !tag.isBlank()) tags.add(tag.toLowerCase()); }
    public void removeTag(String tag) { if (tag != null) tags.remove(tag.toLowerCase()); }
    public boolean hasTag(String tag) { return tag != null && tags.contains(tag.toLowerCase()); }

    @Override public String toString() {
        return "Subscriber{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", status=" + status +
                ", tags=" + tags +
                '}';
    }
}

class EmailTemplate {
    private final String templateId;
    private String name;
    private String subject;
    private String body; 
    private final Set<String> placeholders = new HashSet<>();

    public EmailTemplate(String templateId, String name, String subject, String body) {
        this.templateId = templateId;
        this.name = name;
        this.subject = subject;
        this.body = body;
        extractPlaceholdersFromBody();
    }

    private void extractPlaceholdersFromBody() {
        placeholders.clear();
        if (body == null) return;
        int i = 0;
        while ((i = body.indexOf("{{", i)) >= 0) {
            int j = body.indexOf("}}", i + 2);
            if (j > i) {
                String key = body.substring(i + 2, j).trim();
                if (!key.isBlank()) placeholders.add(key);
                i = j + 2;
            } else break;
        }
    }

    public String getTemplateId() { return templateId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; extractPlaceholdersFromBody(); }
    public Set<String> getPlaceholders() { return Collections.unmodifiableSet(placeholders); }

    public boolean hasPlaceholder(String key) { return placeholders.contains(key); }
    public void addPlaceholder(String key) { if (key != null && !key.isBlank()) placeholders.add(key); }
    public void removePlaceholder(String key) { if (key != null) placeholders.remove(key); }

    public String render(Map<String, String> data) {
        String rendered = body;
        if (rendered == null) return "";
        for (String key : placeholders) {
            String token = "{{" + key + "}}";
            String val = (data != null) ? data.getOrDefault(key, token) : token;
            rendered = rendered.replace(token, val);
        }
        return rendered;
    }

    public String previewFor(Subscriber s) {
        Map<String, String> data = new HashMap<>();
        data.put("name", s.getName());
        data.put("email", s.getEmail());
        return render(data);
    }
}
abstract class Campaign {
    public static class Metrics {
        private int sent;
        private int delivered;
        private int opened;
        private int clicked;
        private int bounced;
        private int unsubscribed;

        public synchronized void incrSent(int n) { sent += Math.max(0, n); }
        public synchronized void incrDelivered(int n) { delivered += Math.max(0, n); }
        public synchronized void incrOpened(int n) { opened += Math.max(0, n); }
        public synchronized void incrClicked(int n) { clicked += Math.max(0, n); }
        public synchronized void incrBounced(int n) { bounced += Math.max(0, n); }
        public synchronized void incrUnsubscribed(int n) { unsubscribed += Math.max(0, n); }

        public int getSent() { return sent; }
        public int getDelivered() { return delivered; }
        public int getOpened() { return opened; }
        public int getClicked() { return clicked; }
        public int getBounced() { return bounced; }
        public int getUnsubscribed() { return unsubscribed; }
        public double openRate() { return sent == 0 ? 0 : (opened * 100.0 / sent); }
        public double clickRate() { return sent == 0 ? 0 : (clicked * 100.0 / sent); }
        public double bounceRate() { return sent == 0 ? 0 : (bounced * 100.0 / sent); }
        public double unsubscribeRate() { return sent == 0 ? 0 : (unsubscribed * 100.0 / sent); }
    }

    protected final String campaignId;
    protected String name;
    protected EmailTemplate template;
    protected List<Subscriber> audience = new ArrayList<>();
    protected LocalDateTime scheduleTime;
    protected String recurrence; 
    protected final Metrics metrics = new Metrics();

    public Campaign(String campaignId, String name, EmailTemplate template) {
        this.campaignId = campaignId;
        this.name = name;
        this.template = template;
    }

    public String getCampaignId() { return campaignId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public EmailTemplate getTemplate() { return template; }
    public void setTemplate(EmailTemplate template) { this.template = template; }
    public List<Subscriber> getAudience() { return Collections.unmodifiableList(audience); }
    public LocalDateTime getScheduleTime() { return scheduleTime; }
    public String getRecurrence() { return recurrence; }
    public Metrics getMetrics() { return metrics; }


    public void createAudience(Collection<Subscriber> pool, Predicate<Subscriber> filter) {
        audience = new ArrayList<>();
        for (Subscriber s : pool) if (filter.test(s)) audience.add(s);
    }

    public void schedule(LocalDateTime when) { this.scheduleTime = when; this.recurrence = null; }
    public void schedule(LocalDateTime when, String recurrence) { this.scheduleTime = when; this.recurrence = recurrence; }
    public void schedule() { this.scheduleTime = LocalDateTime.now(); this.recurrence = null; }

    public void sendNow() {
        this.scheduleTime = LocalDateTime.now();
        simulateDelivery();
    }


    protected void simulateDelivery() {
        int eligible = 0;
        for (Subscriber s : audience) if (s.getStatus() == SubscriberStatus.ACTIVE) eligible++;
        if (eligible == 0) return;

        metrics.incrSent(eligible);
        int delivered = (int) Math.round(eligible * 0.95);
        metrics.incrDelivered(delivered);
        int bounced = eligible - delivered;
        metrics.incrBounced(bounced);

        ThreadLocalRandom r = ThreadLocalRandom.current();
        int opened = (int) Math.round(delivered * baseOpenRate() * (0.8 + r.nextDouble(0.4)));
        opened = Math.min(opened, delivered);
        metrics.incrOpened(opened);

        int clicked = (int) Math.round(opened * baseClickRate() * (0.8 + r.nextDouble(0.4)));
        clicked = Math.min(clicked, opened);
        metrics.incrClicked(clicked);

        int unsub = Math.max(0, (int) Math.round(delivered * baseUnsubRate() * (0.8 + r.nextDouble(0.4))));
        metrics.incrUnsubscribed(unsub);
    }


    protected double baseOpenRate() { return 0.25; }
    protected double baseClickRate() { return 0.04; }
    protected double baseUnsubRate() { return 0.002; }

    public abstract void report(); // Overridden per type

    protected String fmt(double d) { return String.format(Locale.US, "%.2f%%", d); }

    protected void printHeader() {
        System.out.println("\n==== Campaign Report: " + name + " (" + getClass().getSimpleName() + ") ====");
        String when = (scheduleTime == null) ? "n/a" : scheduleTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        System.out.println("ID: " + campaignId + ", Scheduled: " + when + (recurrence != null ? ", Recurrence: " + recurrence : ""));
        System.out.println("Template: " + (template != null ? template.getName() : "n/a"));
        System.out.println("Audience Size: " + audience.size());
    }
}

class PromotionalCampaign extends Campaign {
    public PromotionalCampaign(String id, String name, EmailTemplate template) { super(id, name, template); }
    @Override protected double baseOpenRate() { return 0.28; }
    @Override protected double baseClickRate() { return 0.06; }
    @Override protected double baseUnsubRate() { return 0.003; }

    @Override public void report() {
        printHeader();
        Metrics m = getMetrics();
        System.out.println("Sent: " + m.getSent() + ", Delivered: " + m.getDelivered() + ", Bounced: " + m.getBounced());
        System.out.println("Opened: " + m.getOpened() + " (" + fmt(m.openRate()) + ")");
        System.out.println("Clicked: " + m.getClicked() + " (" + fmt(m.clickRate()) + ")");
        System.out.println("Unsubscribed: " + m.getUnsubscribed() + " (" + fmt(m.unsubscribeRate()) + ")");
        System.out.println("Primary KPI: Revenue proxy via CTR (higher is better). CTR: " + fmt(m.clickRate()));
    }
}

class TransactionalCampaign extends Campaign {
    public TransactionalCampaign(String id, String name, EmailTemplate template) { super(id, name, template); }
    @Override protected double baseOpenRate() { return 0.60; }
    @Override protected double baseClickRate() { return 0.12; }
    @Override protected double baseUnsubRate() { return 0.0005; }

    @Override public void report() {
        printHeader();
        Metrics m = getMetrics();
        System.out.println("Sent: " + m.getSent() + ", Delivered: " + m.getDelivered() + ", Bounced: " + m.getBounced());
        System.out.println("Opened: " + m.getOpened() + " (" + fmt(m.openRate()) + ")");
        System.out.println("Clicked: " + m.getClicked() + " (" + fmt(m.clickRate()) + ")");
        System.out.println("Unsubscribed: " + m.getUnsubscribed() + " (" + fmt(m.unsubscribeRate()) + ")");
        System.out.println("Primary KPI: Delivery & Timeliness (open rate should be very high). Open Rate: " + fmt(m.openRate()));
    }
}

class CampaignService {
    private final Map<String, Subscriber> subscribersByEmail = new HashMap<>();
    private final Map<String, EmailTemplate> templatesById = new HashMap<>();
    private final List<Campaign> campaigns = new ArrayList<>();
    public void addSubscriber(Subscriber s) {
        if (s == null || s.getEmail() == null) return;
        subscribersByEmail.put(s.getEmail().toLowerCase(), s);
    }
    public Optional<Subscriber> getSubscriberByEmail(String email) {
        if (email == null) return Optional.empty();
        return Optional.ofNullable(subscribersByEmail.get(email.toLowerCase()));
    }
    public Collection<Subscriber> allSubscribers() { return subscribersByEmail.values(); }
    public void addTemplate(EmailTemplate t) { if (t != null) templatesById.put(t.getTemplateId(), t); }
    public Optional<EmailTemplate> getTemplate(String id) { return Optional.ofNullable(templatesById.get(id)); }


    public void registerCampaign(Campaign c) { if (c != null) campaigns.add(c); }
    public List<Campaign> allCampaigns() { return Collections.unmodifiableList(campaigns); }


    public List<Subscriber> createAudienceByTag(String tag) {
        List<Subscriber> list = new ArrayList<>();
        for (Subscriber s : subscribersByEmail.values())
            if (s.getStatus() == SubscriberStatus.ACTIVE && s.hasTag(tag)) list.add(s);
        return list;
    }
    public List<Subscriber> createAudience(Predicate<Subscriber> filter) {
        List<Subscriber> list = new ArrayList<>();
        for (Subscriber s : subscribersByEmail.values()) if (filter.test(s)) list.add(s);
        return list;
    }


    public void scheduleCampaign(Campaign c, LocalDateTime when) { c.schedule(when); }
    public void scheduleCampaign(Campaign c, LocalDateTime when, String recurrence) { c.schedule(when, recurrence); }
    public void sendCampaignNow(Campaign c) { c.sendNow(); }


    public void trackOpen(Campaign c, int n) { c.getMetrics().incrOpened(n); }
    public void trackClick(Campaign c, int n) { c.getMetrics().incrClicked(n); }
    public void trackUnsubscribe(Campaign c, int n) { c.getMetrics().incrUnsubscribed(n); }


    public void renderAllReports() {
        System.out.println("\n================ All Campaign Reports ================");
        for (Campaign c : campaigns) { 
            c.report();
        }
    }

    public void subscriberGrowthReport(LocalDate since) {
        System.out.println("\n================ Subscriber Growth Report ================");
        long total = subscribersByEmail.size();
        long newSince = subscribersByEmail.values().stream()
                .filter(s -> s.getCreatedAt().toLocalDate().isAfter(since.minusDays(1)))
                .count();
        long active = subscribersByEmail.values().stream().filter(s -> s.getStatus() == SubscriberStatus.ACTIVE).count();
        long unsub = subscribersByEmail.values().stream().filter(s -> s.getStatus() == SubscriberStatus.UNSUBSCRIBED).count();
        long bounced = subscribersByEmail.values().stream().filter(s -> s.getStatus() == SubscriberStatus.BOUNCED).count();
        System.out.println("Total: " + total + ", Active: " + active + ", Unsubscribed: " + unsub + ", Bounced: " + bounced);
        System.out.println("New since " + since + ": " + newSince);
    }
}

public class CampaignAppMain {
    public static void main(String[] args) {
        CampaignService service = new CampaignService();

        Subscriber alice = new Subscriber(UUID.randomUUID().toString(), "Alice", "alice@example.com");
        alice.addTag("vip"); alice.addTag("fashion");
        Subscriber bob = new Subscriber(UUID.randomUUID().toString(), "Bob", "bob@example.com");
        bob.addTag("tech");
        Subscriber chitra = new Subscriber(UUID.randomUUID().toString(), "Chitra", "chitra@example.com");
        chitra.addTag("vip"); chitra.addTag("tech");
        Subscriber dev = new Subscriber(UUID.randomUUID().toString(), "Dev", "dev@example.com");
        dev.addTag("fashion");

        service.addSubscriber(alice);
        service.addSubscriber(bob);
        service.addSubscriber(chitra);
        service.addSubscriber(dev);
        dev.unsubscribe();
        bob.bounce();
        EmailTemplate promoTpl = new EmailTemplate("TPL-PROMO-01", "Diwali Mega Sale",
                "{{name}}, 50% OFF starts now!",
                "Hi {{name}},\nGrab flat 50% OFF on selected items. Use code DIWALI50.\n— Team RetailCo");
        EmailTemplate txnTpl = new EmailTemplate("TPL-TXN-01", "Order Confirmation",
                "Your order is confirmed, {{name}}",
                "Hello {{name}},\nThanks for your purchase. Your order {{orderId}} will ship soon.\n— Team RetailCo");

        service.addTemplate(promoTpl);
        service.addTemplate(txnTpl);
        Campaign promo = new PromotionalCampaign("CMP-1001", "Diwali Flash Promo", promoTpl);
        Campaign txn = new TransactionalCampaign("CMP-2001", "Order Confirmation", txnTpl);


        List<Subscriber> vipAudience = service.createAudienceByTag("vip");
        promo.createAudience(vipAudience, s -> s.getStatus() == SubscriberStatus.ACTIVE);

        List<Subscriber> activeAudience = service.createAudience(s -> s.getStatus() == SubscriberStatus.ACTIVE);
        txn.createAudience(activeAudience, s -> true); 
        service.scheduleCampaign(promo, LocalDateTime.now().plusMinutes(5));
        service.scheduleCampaign(txn, LocalDateTime.now(), "IMMEDIATE");
        service.registerCampaign(promo);
        service.registerCampaign(txn);

        service.sendCampaignNow(promo); 
        service.sendCampaignNow(txn);

        service.trackOpen(promo, 2);
        service.trackClick(promo, 1);
        service.trackUnsubscribe(promo, 1);

        service.trackOpen(txn, 1);
        service.trackClick(txn, 1);

        service.renderAllReports();
        service.subscriberGrowthReport(LocalDate.now().minusDays(7));

        System.out.println("\n=== Template Preview for Alice (Promo) ===");
        System.out.println(promoTpl.previewFor(alice));

        System.out.println("\n=== Template Preview for Chitra (Txn) ===");
        Map<String,String> data = new HashMap<>();
        data.put("name", chitra.getName());
        data.put("email", chitra.getEmail());
        data.put("orderId", "ORD-98765");
        System.out.println(txnTpl.render(data));

        System.out.println("\nDemo complete.");
    }
}
