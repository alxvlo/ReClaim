<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Smart Search"/>
<%@ include file="../includes/header.jsp" %>
<div class="mb-3">
    <h1 class="h3 mb-1">Smart Search <span class="badge ai-badge align-middle">AI</span></h1>
    <p class="text-muted mb-0">Describe the item in your own words. The AI compares it with every open report and lists the closest first.</p>
</div>

<form method="get" action="${ctx}/app/search" class="card card-body mb-4" onsubmit="var b=this.querySelector('button[type=submit]');b.disabled=true;b.textContent='Searching…';">
    <div class="mb-3" role="group" aria-label="Lost or found">
        <input type="radio" class="btn-check" name="type" id="sLost" value="LOST" ${type != 'FOUND' ? 'checked' : ''}>
        <label class="btn btn-outline-danger" for="sLost">I lost something</label>
        <input type="radio" class="btn-check" name="type" id="sFound" value="FOUND" ${type == 'FOUND' ? 'checked' : ''}>
        <label class="btn btn-outline-success" for="sFound">I found something</label>
    </div>
    <div class="mb-3">
        <label for="text" class="form-label">What does it look like?</label>
        <textarea class="form-control" id="text" name="text" rows="3" maxlength="500" required
                  placeholder="e.g. black umbrella with a wooden handle, has a small tear near the tip"><c:out value="${text}"/></textarea>
    </div>
    <div class="row g-3 mb-3">
        <div class="col-md-8">
            <label for="where" class="form-label">Where? <span class="text-muted">(optional)</span></label>
            <input type="text" class="form-control" id="where" name="where" maxlength="150" value="<c:out value='${where}'/>" placeholder="e.g. 5th floor library">
        </div>
        <div class="col-md-4">
            <label for="when" class="form-label">When? <span class="text-muted">(optional)</span></label>
            <input type="date" class="form-control" id="when" name="when" max="${today}" value="<c:out value='${when}'/>">
        </div>
    </div>
    <div><button type="submit" class="btn btn-primary">Find matches</button></div>
</form>

<c:if test="${searched}">
    <c:choose>
        <c:when test="${fallback}">
            <div class="alert alert-secondary">The AI is not available right now, so these are keyword matches for your description.</div>
        </c:when>
        <c:otherwise>
            <h2 class="h5">Closest ${type == 'LOST' ? 'found' : 'lost'} items</h2>
        </c:otherwise>
    </c:choose>
    <c:choose>
        <c:when test="${empty results}">
            <p class="text-muted">Nothing matches yet.</p>
        </c:when>
        <c:otherwise>
            <div class="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-3 mb-4">
                <c:forEach var="h" items="${results}">
                    <c:set var="r" value="${fallback ? h : h.item}"/>
                    <div class="col">
                        <div class="card h-100">
                            <div class="card-body">
                                <c:if test="${not fallback}"><span class="badge ai-badge mb-2">${h.percent}% match</span></c:if>
                                <span class="badge ${r.type == 'LOST' ? 'bg-danger' : 'bg-success'} mb-2"><c:out value="${r.type}"/></span>
                                <span class="badge bg-secondary mb-2"><c:out value="${r.category}"/></span>
                                <h3 class="h5 card-title">
                                    <a href="${ctx}/app/items/view?id=${r.id}" class="stretched-link text-decoration-none"><c:out value="${r.itemName}"/></a>
                                </h3>
                                <p class="card-text text-truncate"><c:out value="${r.description}"/></p>
                            </div>
                            <div class="card-footer small text-muted">
                                <c:out value="${r.dateDisplay}"/><c:if test="${not empty r.location}"> &middot; <c:out value="${r.location}"/></c:if>
                            </div>
                        </div>
                    </div>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>
    <c:if test="${role != 'ADMIN'}">
        <c:url var="fileUrl" value="/app/reports/new">
            <c:param name="type" value="${type}"/>
            <c:param name="description" value="${text}"/>
            <c:param name="location" value="${where}"/>
            <c:param name="dateLostFound" value="${when}"/>
        </c:url>
        <p>Not here? <a class="btn btn-outline-primary btn-sm" href="<c:out value='${fileUrl}'/>">File it as a report</a>
            and Smart Match keeps looking as new reports come in.</p>
    </c:if>
</c:if>
<%@ include file="../includes/footer.jsp" %>
