<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Board"/>
<%@ include file="../includes/header.jsp" %>
<div class="d-flex justify-content-between align-items-center mb-3">
    <h1 class="h3 mb-0">Lost &amp; Found Board</h1>
    <c:if test="${role != 'ADMIN'}">
        <a class="btn btn-primary" href="${ctx}/app/reports/new">Report an item</a>
    </c:if>
</div>

<form method="get" action="${ctx}/app/search" class="card card-body ai-box mb-4">
    <label for="aiText" class="form-label fw-semibold mb-2">Lost something? Describe it and Smart Search <span class="badge ai-badge">AI</span> finds the closest found items.</label>
    <div class="d-flex flex-column flex-md-row gap-2">
        <input type="hidden" name="type" value="LOST">
        <input type="text" class="form-control" id="aiText" name="text" maxlength="500" required placeholder="e.g. black umbrella with a wooden handle, left in the library">
        <button type="submit" class="btn btn-primary text-nowrap">Find matches</button>
    </div>
</form>

<form method="get" action="${ctx}/app/board" class="row g-2 mb-4">
    <div class="col-md-4">
        <input type="search" class="form-control" name="q" placeholder="Search name, description or location" value="<c:out value='${q}'/>">
    </div>
    <div class="col-md-2">
        <select class="form-select" name="type" aria-label="Lost or found">
            <option value="">Lost and found</option>
            <option value="LOST" ${type == 'LOST' ? 'selected' : ''}>Lost only</option>
            <option value="FOUND" ${type == 'FOUND' ? 'selected' : ''}>Found only</option>
        </select>
    </div>
    <div class="col-md-2">
        <select class="form-select" name="category" aria-label="Category">
            <option value="">Any category</option>
            <c:forEach var="cat" items="${form.categories}">
                <option value="<c:out value='${cat}'/>" ${cat == category ? 'selected' : ''}><c:out value="${cat}"/></option>
            </c:forEach>
        </select>
    </div>
    <div class="col-md-2">
        <select class="form-select" name="term" aria-label="Academic term">
            <option value="">Any term</option>
            <c:forEach var="t" items="${form.terms}">
                <option value="<c:out value='${t}'/>" ${t == term ? 'selected' : ''}><c:out value="${t}"/></option>
            </c:forEach>
        </select>
    </div>
    <div class="col-md-1">
        <select class="form-select" name="status" aria-label="Status">
            <option value="">Any</option>
            <option value="OPEN" ${status == 'OPEN' ? 'selected' : ''}>Open</option>
            <option value="CLAIMED" ${status == 'CLAIMED' ? 'selected' : ''}>Claimed</option>
            <option value="RETURNED" ${status == 'RETURNED' ? 'selected' : ''}>Returned</option>
        </select>
    </div>
    <div class="col-md-1 d-grid">
        <button type="submit" class="btn btn-outline-secondary">Go</button>
    </div>
</form>

<c:choose>
    <c:when test="${empty pg.items}">
        <p class="text-muted">No reports match your search.</p>
        <%-- No dead end: carry the search words into a new report or a Smart Search. Someone browsing lost reports has found something. --%>
        <c:if test="${not empty q and role != 'ADMIN'}">
            <c:set var="mine" value="${type == 'LOST' ? 'FOUND' : 'LOST'}"/>
            <c:url var="fileUrl" value="/app/reports/new"><c:param name="type" value="${mine}"/><c:param name="description" value="${q}"/></c:url>
            <c:url var="askUrl" value="/app/search"><c:param name="type" value="${mine}"/><c:param name="text" value="${q}"/></c:url>
            <div class="card card-body next-card">
                <p class="fw-semibold mb-1">Nobody has reported &ldquo;<c:out value="${q}"/>&rdquo; yet.</p>
                <p class="text-muted small mb-3">Smart Search also matches by meaning, not just the words. If nothing turns up, file a report and Smart Match keeps looking for you.</p>
                <div class="d-flex flex-wrap gap-2">
                    <a class="btn btn-primary" href="<c:out value='${askUrl}'/>">Ask Smart Search <span class="badge ai-badge">AI</span></a>
                    <a class="btn btn-outline-secondary" href="<c:out value='${fileUrl}'/>">File a ${mine == 'LOST' ? 'lost' : 'found'} report</a>
                </div>
            </div>
        </c:if>
    </c:when>
    <c:otherwise>
        <div class="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-3">
            <c:forEach var="r" items="${pg.items}">
                <div class="col">
                    <div class="card h-100 tag" data-type="${r.type}" data-cat="<c:out value='${r.category}'/>">
                        <div class="card-body">
                            <div class="tag-head">
                                <span class="tag-mark" aria-hidden="true"></span>
                                <span class="tag-ref"><strong><c:out value="${r.type}"/></strong> &middot; No.&nbsp;${r.ref}</span>
                                <c:if test="${r.status != 'OPEN'}"><span class="badge stamp ms-auto" data-status="${r.status}"><c:out value="${r.status}"/></span></c:if>
                            </div>
                            <span class="badge bg-secondary mb-2"><c:out value="${r.category}"/></span>
                            <h2 class="h5 card-title">
                                <a href="${ctx}/app/items/view?id=${r.id}" class="stretched-link text-decoration-none">
                                    <c:out value="${r.itemName}"/>
                                </a>
                            </h2>
                            <p class="card-text text-truncate"><c:out value="${r.description}"/></p>
                        </div>
                        <div class="card-footer small text-muted">
                            <c:out value="${r.dateDisplay}"/><c:if test="${not empty r.location}"> &middot; <c:out value="${r.location}"/></c:if>
                            &middot; <c:out value="${r.term}"/>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>
    </c:otherwise>
</c:choose>
<div class="mt-3"><%@ include file="../includes/pager.jsp" %></div>
<%@ include file="../includes/footer.jsp" %>
